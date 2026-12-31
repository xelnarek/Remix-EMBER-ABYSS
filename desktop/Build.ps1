param(
    [string]$JdkHome=$env:JAVA_HOME,
    [string]$SeedDirectory='',
    [string]$GradleCache=(Join-Path $HOME '.gradle\caches\modules-2\files-2.1'),
    [switch]$NoNetwork,
    [switch]$Package,
    [switch]$Smoke,
    [string]$RuntimeImage=''
)
$ErrorActionPreference='Stop'
if(!$JdkHome){throw 'Set JAVA_HOME to a Windows 64-bit JDK 17+ or pass -JdkHome.'}
$bin=Join-Path $JdkHome 'bin'
foreach($n in @('java.exe','javac.exe','jar.exe')){if(!(Test-Path (Join-Path $bin $n))){throw "Missing JDK executable: $n"}}
function Run-Tool([string]$Name,[string[]]$Arguments){
    & (Join-Path $bin $Name) @Arguments
    if($LASTEXITCODE -ne 0){throw "$Name failed with exit $LASTEXITCODE"}
}
$build=Join-Path $PSScriptRoot 'build'
$deps=Join-Path $build 'deps'
$stage=Join-Path $build ('run-'+[Guid]::NewGuid().ToString('N'))
$classes=Join-Path $stage 'classes'
$testClasses=Join-Path $stage 'test-classes'
$input=Join-Path $stage 'package-input'
New-Item -ItemType Directory -Force $deps,$classes,$testClasses,$input|Out-Null
$compiler=@();$runtime=@()
foreach($line in Get-Content (Join-Path $PSScriptRoot 'dependencies.lock')){
    if(!$line.Trim() -or $line.StartsWith('#')){continue}
    $role,$group,$artifact,$version,$classifier,$sha=$line.Split(';')
    $name="$artifact-$version"+$(if($classifier){"-$classifier"})+'.jar'
    $dest=Join-Path $deps $name
    if(!(Test-Path $dest)){
        $source=$null
        if($SeedDirectory -and (Test-Path (Join-Path $SeedDirectory $name))){$source=Join-Path $SeedDirectory $name}
        if(!$source){
            $cached=Join-Path $GradleCache "$group\$artifact\$version"
            if(Test-Path $cached){$source=(Get-ChildItem -LiteralPath $cached -Recurse -Filter $name | Where-Object Name -eq $name|Select-Object -First 1).FullName}
        }
        if($source){Copy-Item -LiteralPath $source -Destination $dest}
        elseif($NoNetwork){throw "Dependency not cached: $name"}
        else{
            $url='https://repo.maven.apache.org/maven2/'+$group.Replace('.','/')+"/$artifact/$version/$name"
            Invoke-WebRequest -Uri $url -OutFile $dest -UseBasicParsing
        }
    }
    if((Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash -ne $sha){throw "Dependency hash mismatch: $name (remove this cached file and retry from a trusted source)"}
    if($role -in @('compiler','both')){$compiler+=$dest}
    if($role -in @('runtime','both')){$runtime+=$dest;Copy-Item -LiteralPath $dest -Destination $input}
}
$cp=$runtime -join ';'
$javas=@(Get-ChildItem (Join-Path $PSScriptRoot 'src\main\java') -Recurse -Filter '*.java'|ForEach-Object FullName)
$kotlins=@(Get-ChildItem (Join-Path $PSScriptRoot 'src\main\kotlin') -Recurse -Filter '*.kt'|ForEach-Object FullName)
Run-Tool 'javac.exe' (@('--release','17','-encoding','UTF-8','-cp',$cp,'-d',$classes)+$javas)
Run-Tool 'java.exe' (@('-Xmx1g','-cp',($compiler -join ';'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','17','-classpath',"$cp;$classes",'-d',$classes)+$kotlins)
Run-Tool 'javac.exe' @('--release','17','-encoding','UTF-8','-cp',$classes,'-d',$testClasses,(Join-Path $PSScriptRoot 'src\test\java\DesktopRulesTest.java'))
Run-Tool 'java.exe' @('-cp',"$testClasses;$classes",'DesktopRulesTest')
$testKotlin = Join-Path $PSScriptRoot 'src\test\kotlin\DesktopArsenalTest.kt'
Run-Tool 'java.exe' @('-Xmx1g','-cp',($compiler -join ';'),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','17','-classpath',"$cp;$classes",'-d',$testClasses,$testKotlin)
Run-Tool 'java.exe' @('-cp',"$testClasses;$classes;$cp",'com.example.ember.desktop.DesktopArsenalTest')
$jar=Join-Path $input 'EmberAbyssDesktop.jar'
Run-Tool 'jar.exe' @('--create','--file',$jar,'-C',$classes,'.')
if($Smoke -and !$Package){
    Run-Tool 'java.exe' @('-Xmx1g','-cp',"$jar;$cp",'com.example.ember.desktop.MainKt','--smoke',(Join-Path $stage 'qa'))
}
if($Package){
    $appImage=Join-Path $stage 'app-image'
    $opts=@('--type','app-image','--input',$input,'--dest',$appImage,'--name','EmberAbyssAIStudio','--app-version','0.5.0','--main-jar','EmberAbyssDesktop.jar','--main-class','com.example.ember.desktop.MainKt','--java-options','-Xmx1g')
    if($RuntimeImage){$opts+=@('--runtime-image',$RuntimeImage)}
    Run-Tool 'jpackage.exe' $opts
    $app=Join-Path $appImage 'EmberAbyssAIStudio'
    if($Smoke){
        $qa=Join-Path $stage 'qa'
        $proc=Start-Process -FilePath (Join-Path $app 'EmberAbyssAIStudio.exe') -ArgumentList @('--smoke',('"'+$qa+'"')) -WorkingDirectory $app -PassThru -WindowStyle Hidden
        if(!$proc.WaitForExit(120000)){$proc.Kill();throw 'Native smoke test timed out'}
        if($proc.ExitCode -ne 0){throw "Native smoke test exit $($proc.ExitCode)"}
        $result=Get-Content -LiteralPath (Join-Path $qa 'desktop-smoke-result.txt') -Raw
        if($result -notmatch 'DESKTOP SMOKE PASS'){throw 'Missing native smoke pass'}
        Write-Output $result
    }
    $zip=Join-Path $stage 'Remix-EMBER-ABYSS-Windows-x64-0.5.0-Hybrid.zip'
    Compress-Archive -Path $app -DestinationPath $zip
    Write-Output "ZIP: $zip"
    Get-FileHash -LiteralPath $zip -Algorithm SHA256
}
Write-Output "Build output: $stage"
