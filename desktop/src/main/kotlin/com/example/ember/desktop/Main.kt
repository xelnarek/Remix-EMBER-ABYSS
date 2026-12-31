package com.example.ember.desktop

import com.example.ember.audio.AudioEngine3D
import com.example.ember.data.ProfileStore
import com.example.ember.game.GameSimulation
import com.example.ember.gfx.EmberRenderer
import com.example.ember.model.*
import org.lwjgl.BufferUtils
import org.lwjgl.glfw.GLFW.*
import org.lwjgl.glfw.GLFWErrorCallback
import org.lwjgl.opengl.GL
import org.lwjgl.opengl.GL33C.*
import java.awt.*
import java.awt.image.BufferedImage
import java.io.File
import java.nio.ByteBuffer
import javax.imageio.ImageIO
import kotlin.math.*

private class DesktopHud {
    private val w=960; private val h=540; private val pw=1920; private val ph=1080
    private val panel=BufferedImage(pw,ph,BufferedImage.TYPE_INT_ARGB)
    private val pixels=BufferUtils.createByteBuffer(pw*ph*4)
    private val tex=glGenTextures(); private val vao=glGenVertexArrays()
    private val program=glCreateProgram()
    private var updated=0L
    init {
        val vs=shader(GL_VERTEX_SHADER,"""#version 330 core
out vec2 uv;
void main(){ vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2); uv=vec2(p.x,1.0-p.y); gl_Position=vec4(p*2.0-1.0,0.0,1.0); }""")
        val fs=shader(GL_FRAGMENT_SHADER,"""#version 330 core
in vec2 uv; out vec4 color; uniform sampler2D overlay;
void main(){color=texture(overlay,uv);}""")
        glAttachShader(program,vs);glAttachShader(program,fs);glLinkProgram(program)
        check(glGetProgrami(program,GL_LINK_STATUS)!=0){glGetProgramInfoLog(program)}
        glDeleteShader(vs);glDeleteShader(fs)
        glBindTexture(GL_TEXTURE_2D,tex)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,pw,ph,0,GL_RGBA,GL_UNSIGNED_BYTE,null as ByteBuffer?)
    }
    private fun shader(type:Int,src:String):Int{
        val s=glCreateShader(type);glShaderSource(s,src);glCompileShader(s)
        check(glGetShaderi(s,GL_COMPILE_STATUS)!=0){glGetShaderInfoLog(s)}
        return s
    }
    fun draw(s:HudSnapshot, settings:GameSettings, profile:UserProfile, fw:Int,fh:Int, hover:Int, speed:Float, momentum:Boolean, sheet:Int, workshopMessage:String, synergyPage:Int, force:Boolean=false){
        val now=System.nanoTime()
        if(force||now-updated>100_000_000L){
            updated=now
            val g=panel.createGraphics()
            try{
                g.composite=AlphaComposite.Clear;g.fillRect(0,0,pw,ph);g.composite=AlphaComposite.SrcOver;g.scale(2.0,2.0);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON)
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
                val gold=Color(238,172,78);val pale=Color(244,235,216);val ice=Color(97,231,218)
                fun line(text:String,x:Int,y:Int,size:Int=16,col:Color=pale,bold:Boolean=false){
                    g.font=Font("Segoe UI",if(bold)Font.BOLD else Font.PLAIN,size);g.color=col;g.drawString(text,x,y)
                }
                fun plate(x:Int,y:Int,bw:Int,bh:Int){g.color=Color(10,8,16,215);g.fillRoundRect(x,y,bw,bh,10,10);g.color=Color(174,118,62,180);g.drawRoundRect(x,y,bw,bh,10,10)}
                fun center(text:String,y:Int,size:Int=20,col:Color=pale){g.font=Font("Segoe UI",Font.BOLD,size);line(text,(w-g.fontMetrics.stringWidth(text))/2,y,size,col,true)}
                when(s.mode){
                    GameMode.MENU,GameMode.OPTIONS,GameMode.CODEX,GameMode.PAUSED,GameMode.CHOICE,GameMode.DEAD -> {
                        val layout=if(sheet>0)sheet else when(s.mode){GameMode.CHOICE->3;GameMode.DEAD->4;GameMode.PAUSED->if(s.stageCleared)5 else 2;else->1}
                        if(layout==1){
                            g.paint=GradientPaint(0f,0f,Color(5,4,9,253),760f,0f,Color(5,4,9,20));g.fillRect(0,0,w,h)
                            g.paint=GradientPaint(0f,430f,Color(9,5,12,0),0f,540f,Color(9,5,12,240));g.fillRect(0,430,w,110)
                            g.color=Color(174,118,62,150);g.drawLine(52,30,384,30);g.drawLine(52,125,384,125)
                            line("E M B E R   A B Y S S",52,84,34,gold,true);line("R E M I X   /   W I N D O W S",55,109,13,pale)
                            plate(578,365,332,105);line("WYBRANY BOHATER",598,389,13,ice,true);line(settings.selectedClass.displayName,598,415,22,gold,true)
                            line(settings.effectiveWeapon().title.take(34),598,438,15,pale);line("Rekord "+String.format("%.1f s",profile.bestTimeSec)+"  •  Odłamki "+profile.ashShards,598,458,13,pale)
                            line("Mysz lub TAB / ↑ ↓ / ENTER",52,502,13,pale);line("0.5.0  •  OFFLINE",760,502,13,gold,true)
                        } else { plate(72,40,816,464);center(when(layout){1->"EMBER ABYSS";2->"PAUZA";3->"WYBIERZ DAR OTCHŁANI";4->"OTCHŁAŃ CIĘ POCHŁONĘŁA";5->"ETAP UKOŃCZONY";6->"OPCJE  /  WINDOWS";7->"KARTA BOHATERA";8->"KUŹNIA POPIOŁU";9->"WYBIERZ ROZDZIAŁ";10->"OPUŚCIĆ OTCHŁAŃ?";11->"ARSENAŁ I RUNY";12->"SYNERGIE / BUILD";else->""},if(layout==1)98 else if(layout==8)102 else 120,if(layout==1)44 else 34,gold)}

                        if(layout==4)center("Czas "+String.format("%.1f s",s.timeSec)+"  •  Pokonani "+s.kills,242,22,ice)
                        if(layout==5)center("Gwiazdki: "+s.stageStarsEarned+" / 3  •  +"+s.stageRewardShards+" odłamków",250,19,ice)
                        if(layout==2)center("WASD / mysz / LPM  •  F11 ekran  •  F7 czułość",195,17,ice)
                        val menuLabels=mapOf(1 to "GRAJ  /  KAMPANIA",52 to "PRZETRWANIE",16 to "BOHATER / BUILD",30 to "KUŹNIA",15 to "USTAWIENIA",53 to "WYJDŹ")
                        fun onOff(value:Boolean)=if(value)"WŁ." else "WYŁ."
                        val optionLabels=mapOf(20 to "ASYSTA CELOWANIA: "+onOff(settings.aimAssist),21 to "AUTO-ATAK: "+onOff(settings.autoFire),22 to "ROZMYCIE RUCHU: "+onOff(settings.motionBlurEnabled),23 to "GŁĘBIA OSTROŚCI: "+onOff(settings.dofEnabled),24 to "HDR RENDERERA: "+onOff(settings.hdrEnabled),25 to "AUTO ROZDZIELCZOŚĆ: "+onOff(settings.autoResolution),26 to "FOV: "+settings.baseFovDeg.toInt()+"°",27 to "MNIEJ WSTRZĄSÓW: "+onOff(settings.reducedShake),29 to "WRÓĆ",30 to "KUŹNIA / ULEPSZENIA",31 to "◀ KLASA",32 to "KLASA ▶",4 to "ARSENAŁ / RUNY",5 to "GRAFIKA "+settings.quality.label,17 to (fw.toString()+"×"+fh),7 to "PEŁNY EKRAN",8 to "MYSZ "+String.format("%.2f",settings.sensitivity),9 to "PĘD "+onOff(momentum),54 to "WYJDŹ",69 to "ROZPOCZNIJ WYBRANY ETAP",93 to "SYNERGIE",94 to "POPRZEDNIA",95 to "NASTĘPNA")
                        fun fit(text:String,bw:Int,size:Int):Int{var sz=size;while(sz>10){g.font=Font("Segoe UI",Font.BOLD,sz);if(g.fontMetrics.stringWidth(text)<=bw-16)break;sz--};return sz}
                        fun wrapped(text:String,x:Int,y:Int,maxWidth:Int,size:Int,col:Color){g.font=Font("Segoe UI",Font.PLAIN,size);var row="";var yy=y;for(word in text.split(' ')){val next=if(row.isEmpty())word else row+" "+word;if(g.fontMetrics.stringWidth(next)>maxWidth&&row.isNotEmpty()){line(row,x,yy,size,col);yy+=size+5;row=word}else row=next};if(row.isNotEmpty())line(row,x,yy,size,col)}
                        if(layout==6)center("Ustawienia profilu zapisywane. Ekran i pęd dotyczą tej sesji.",439,13,ice)
                        if(layout==7){val c=settings.selectedClass;val weapon=settings.effectiveWeapon();val mastery=profile.masteryXp(c);center(c.displayName+"  •  Mistrzostwo "+profile.masteryLevel(c)+"/5  •  "+mastery+" PD",165,22,gold);plate(116,181,728,94);line("PASYW: "+c.passiveTitle,136,208,17,ice,true);wrapped(c.passiveDesc,136,231,688,15,pale);line("TARCZA "+c.maxShield+"   |   RUCH "+c.moveSpeed+"   |   ULT "+c.ultName,136,263,14,gold,true);plate(116,288,728,115);line(weapon.title,136,316,20,ice,true);line("Obrażenia "+weapon.damage+"  •  czas salwy "+weapon.fireRate+" s  •  pociski "+weapon.pelletCount,136,341,15,pale);wrapped("ALT: "+weapon.altFireName+" — "+weapon.altFireDesc,136,366,688,14,gold)}
                        if(layout==8){center("ODŁAMKI POPIOŁU: "+profile.ashShards,132,17,ice);if(workshopMessage.isNotBlank())center(workshopMessage.take(100),413,14,gold)}
                        if(layout==9)center("Wybierz odblokowaną misję. Kolejne etapy zdobywasz w kampanii.",418,13,ice)
                        if(layout==10)center("Postęp profilu jest zapisany. Czy zakończyć grę?",252,20,pale)
                        val selectedWeapon=settings.effectiveWeapon()
                        val selectedRune=ForgedRune.entries.firstOrNull{it.targetWeapon==selectedWeapon}
                        if(layout==11){
                            plate(540,145,304,230)
                            line(selectedWeapon.title,552,171,17,gold,true)
                            wrapped(selectedWeapon.subtitle,552,191,280,12,pale)
                            line("OBR. "+selectedWeapon.damage+"  |  INTERWAŁ "+selectedWeapon.fireRate+" s",552,218,12,ice,true)
                            line("POCISKI / SALWA "+selectedWeapon.pelletCount+"  |  ALT "+selectedWeapon.altFireCooldown+" s",552,237,12,pale)
                            line(selectedWeapon.altFireName,552,260,15,gold,true)
                            wrapped(selectedWeapon.altFireDesc,552,278,280,12,pale)
                            if(selectedRune!=null){line("RUNA: "+selectedRune.synergyName,552,321,13,ice,true);wrapped(selectedRune.bonusDesc,552,340,280,12,pale)}
                            else line("Brak runy przypisanej do tej broni.",552,340,12,pale)
                            line("Odłamki: "+profile.ashShards,116,456,14,gold,true)
                            if(workshopMessage.isNotBlank())wrapped(workshopMessage,116,477,402,12,ice)
                        }
                        if(layout==12){
                            val total=(SynergyDef.entries.size+3)/4
                            val page=synergyPage.coerceIn(0,total-1)
                            for((i,synergy) in SynergyDef.entries.drop(page*4).take(4).withIndex()){
                                val x=if(i%2==0)116 else 494;val y=145+(i/2)*126
                                plate(x,y,350,112)
                                line(synergy.title,x+14,y+23,16,gold,true)
                                wrapped(synergy.partA+" + "+synergy.partB,x+14,y+43,322,13,ice)
                                wrapped(synergy.effectSummary,x+14,y+69,322,12,pale)
                            }
                            center("Synergie zdobywasz w trakcie próby • "+(page+1)+"/"+total,418,13,ice)
                        }
                        for(b in DesktopRules.buttons(layout)){
                            val idx=b.id()-11;val choice=if(layout==3)s.choices.getOrNull(idx) else null
                            if(layout==3&&idx in 0..2&&choice==null)continue
                            val upgrade=if(layout==8)MetaUpgrade.entries.getOrNull(b.id()-40)else null;val rank=if(upgrade==null)0 else profile.metaRank(upgrade);val cost=if(upgrade==null)0 else upgrade.baseCost+rank*upgrade.costStep;val stage=if(layout==9)CampaignStage.entries.getOrNull(b.id()-60) else null;val arsenalWeapon=if(layout==11)WeaponDef.entries.getOrNull(b.id()-80)else null;if(layout==11&&b.id() in 80..91&&arsenalWeapon==null)continue;if(layout==11&&b.id()==92&&selectedRune==null)continue;val runeButton=layout==11&&b.id()==92;val disabled=(runeButton&&selectedRune!=null&&(profile.isRuneForged(selectedRune)||profile.ashShards<selectedRune.cost))||(upgrade!=null&&(rank>=upgrade.maxRank||profile.ashShards<cost))||(stage!=null&&!profile.isStageUnlocked(stage));g.color=if(disabled)Color(28,27,30,235)else if(hover==b.id())Color(90,51,28,245) else Color(24,18,23,240);g.fillRoundRect(b.x(),b.y(),b.w(),b.h(),10,10)
                            g.color=if(hover==b.id()||b.id()==1||stage?.id==settings.selectedStageId||arsenalWeapon==selectedWeapon)gold else Color(120,87,64);g.drawRoundRect(b.x(),b.y(),b.w(),b.h(),10,10)
                            val label=if(arsenalWeapon!=null)arsenalWeapon.title else if(runeButton&&selectedRune!=null)if(profile.isRuneForged(selectedRune))"RUNA AKTYWNA" else "PRZEKUJ RUNĘ / "+selectedRune.cost+" ODŁ." else if(stage!=null)stage.codeLabel+"  "+stage.title else if(upgrade!=null)upgrade.title else if(layout==1)menuLabels[b.id()]?:"" else if(layout>=6)optionLabels[b.id()]?:"" else if(b.id()==15)"OPCJE / F5" else choice?.title?:when(b.id()){1->when(layout){2->"WZNÓW";5->"KOLEJNY ETAP";else->"NOWA PRÓBA"};10->"MENU GŁÓWNE";14->if(layout==3)"LOSUJ PONOWNIE ("+s.rerollsRemaining+")" else "POWTÓRZ";else->""}
                            val size=fit(label,b.w(),if(layout==1||b.id()==1)19 else 15);g.font=Font("Segoe UI",Font.BOLD,size)
                            line(label,if(choice!=null)b.x()+18 else b.x()+(b.w()-g.fontMetrics.stringWidth(label))/2,if(stage!=null||upgrade!=null)b.y()+22 else if(choice!=null)b.y()+25 else b.y()+b.h()/2+size/3,size,if(disabled)Color(150,145,143) else if(b.id()==1)gold else pale,true)
                            if(stage!=null){line(if(disabled)"ZABLOKOWANA" else if(stage.id==settings.selectedStageId)"WYBRANA" else "DOSTĘPNA",b.x()+12,b.y()+42,12,if(disabled)pale else gold,true);wrapped(stage.objectiveLabel,b.x()+12,b.y()+57,b.w()-24,11,ice)};if(choice!=null)line(choice.description.take(90),b.x()+18,b.y()+49,13,pale);if(upgrade!=null){val info=if(rank>=upgrade.maxRank)"MAKSIMUM" else "RANGA "+rank+"/"+upgrade.maxRank+"  •  "+cost+" ODŁ.";line(info,b.x()+12,b.y()+39,12,if(disabled)pale else gold,true);wrapped(upgrade.desc,b.x()+12,b.y()+52,b.w()-24,11,ice)}
                        }

                    }
                    else -> {
                        plate(12,12,270,115);line("%.1f s   •   FALA %d".format(s.timeSec,s.wave),26,39,23,gold,true)
                        line("Tarcza ${"%.1f".format(s.shield)} / ${"%.1f".format(s.maxShield)}  ·  Klejnoty ${s.gems}",26,67)
                        line("POZ. ${s.level}    POK. ${s.kills}    ${s.activeWeaponName}",26,96,14,ice,true)
                        plate(w-240,12,228,100);line("ULT ${(s.ultCharge*100).toInt().coerceIn(0,100)}%  •  DZWON ${(s.bellCharge*100).toInt().coerceIn(0,100)}%",w-226,39,15,gold,true)
                        line("${s.fpsEstimate} FPS  •  ${s.difficultyLabel}",w-226,67,14)
                        line("PĘD "+String.format("%.1f",speed)+" m/s  •  "+fw+"×"+fh,w-226,88,13,ice,true);if(s.stageObjectiveText.isNotBlank()){plate(12,134,270,62);line(s.stageTitle.take(28),26,158,15,gold,true);line(s.stageObjectiveText.take(36),26,181,14,ice)};if(s.bossActive){plate(240,15,480,45);center(s.bossName,35,16,gold);g.color=Color(130,20,35);g.fillRect(254,43,((452*s.bossHpRatio).coerceIn(0f,452f)).toInt(),5)}
                        if(s.mode==GameMode.PLAYING){
                            val progress=s.xpProgress.coerceIn(0f,1f);g.color=Color(26,20,30,220);g.fillRoundRect(26,108,240,8,5,5);g.color=ice;g.fillRoundRect(26,108,(240*progress).toInt(),8,5,5)
                            for(d in s.damageNumbers.take(16)){val x=DesktopRules.projectedX(fw,fh,d.xNorm.toDouble());val y=DesktopRules.projectedY(fw,fh,d.yNorm.toDouble());if(!DesktopRules.damageVisible(x,y,d.amount,d.alpha))continue;val a=(255*d.alpha.coerceIn(0f,1f)).toInt();val text=if(d.isCrit)"KRYT "+d.amount else d.amount.toString();val size=if(d.isCrit)20 else 16;g.font=Font("Segoe UI",Font.BOLD,size);val xx=x-g.fontMetrics.stringWidth(text)/2;line(text,xx+1,y+2,size,Color(0,0,0,a),true);line(text,xx,y,size,if(d.isCrit)Color(255,195,90,a)else Color(235,240,246,a),true)}
                            g.color=if(s.hitMarker>0)gold else pale;g.drawLine(w/2-9,h/2,w/2-3,h/2);g.drawLine(w/2+3,h/2,w/2+9,h/2);g.drawLine(w/2,h/2-9,w/2,h/2-3);g.drawLine(w/2,h/2+3,w/2,h/2+9)}
                        if(s.subtitleText.isNotBlank())center(s.subtitleText.take(100),h-65,16,ice)
                        if(s.narratorLine.isNotBlank())center(s.narratorLine.take(105),h-90,15,pale)
                        if(s.mode==GameMode.CUTSCENE_INTRO||s.mode==GameMode.CUTSCENE_BOSS){center(s.cutsceneTitle,h/2-20,35,gold);center(s.cutsceneSubtitle.take(100),h/2+22,16)}
                        line("WASD  •  LPM  •  SHIFT  •  SPACJA  •  B / E / PPM  •  ESC",16,h-15,12,ice)
                    }
                }
            }finally{g.dispose()}
            pixels.clear()
            for(a in (panel.raster.dataBuffer as java.awt.image.DataBufferInt).data){pixels.put((a shr 16).toByte()).put((a shr 8).toByte()).put(a.toByte()).put((a ushr 24).toByte())}
            pixels.flip();glBindTexture(GL_TEXTURE_2D,tex);glTexSubImage2D(GL_TEXTURE_2D,0,0,0,pw,ph,GL_RGBA,GL_UNSIGNED_BYTE,pixels)
        }
        glBindFramebuffer(GL_FRAMEBUFFER,0);val vw=DesktopRules.viewW(fw,fh);val vh=DesktopRules.viewH(fw,fh);glViewport((fw-vw)/2,(fh-vh)/2,vw,vh)
        glDisable(GL_DEPTH_TEST);glDisable(GL_CULL_FACE);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA)
        glUseProgram(program);glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,tex);glUniform1i(glGetUniformLocation(program,"overlay"),0);glBindVertexArray(vao);glDrawArrays(GL_TRIANGLES,0,3)
        glBindVertexArray(0);glDisable(GL_BLEND);glEnable(GL_DEPTH_TEST);glEnable(GL_CULL_FACE)
    }
    fun release(){glDeleteTextures(tex);glDeleteVertexArrays(vao);glDeleteProgram(program)}
}

fun main(args:Array<String>){
    val smoke="--smoke" in args
    val smokePath=args.getOrNull(args.indexOf("--smoke")+1)?.takeUnless{it.startsWith("--")}
    val folder=if(smoke) File(smokePath?:"desktop-smoke").apply{mkdirs()} else File(System.getenv("LOCALAPPDATA")?:System.getProperty("user.home"),"EmberAbyss-AIStudio").apply{mkdirs()}
    val hadProfile=File(folder,"ember_profile.json").exists();val store=ProfileStore(folder);var profile=store.loadOrDetect();if(!hadProfile){profile=profile.copy(settings=profile.settings.copy(autoFire=false));store.save(profile)}
    val audio=AudioEngine3D()
    var snapshot=HudSnapshot()
        lateinit var sim:GameSimulation
    sim=GameSimulation(audio,{result->
        if(!smoke){
            profile=store.recordRun(profile.copy(settings=sim.settings),result)
            if(sim.stageCleared)profile=store.recordStageClear(profile,sim.activeStage,sim.stageStarsEarned,0)
            store.save(profile)
            sim.bestTimeSec=profile.bestTimeSec;sim.metaRanks=profile.metaRanks;sim.bestiaryKills=profile.bestiaryKills;sim.forgedRunes=profile.forgedRunes
        }
    })
    sim.settings=profile.settings.copy(gyroEnabled=false,simpleMobileControls=false);sim.metaRanks=profile.metaRanks;sim.bestiaryKills=profile.bestiaryKills;sim.forgedRunes=profile.forgedRunes;sim.bestTimeSec=profile.bestTimeSec
    val err=GLFWErrorCallback.createPrint(System.err).set()
    check(glfwInit()){"Could not initialize native GLFW"}
    glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);glfwWindowHint(GLFW_VISIBLE,if(smoke) GLFW_FALSE else GLFW_TRUE)
    val display=glfwGetVideoMode(glfwGetPrimaryMonitor());val requestedW=if(smoke)1920 else minOf(1920,display?.width()?:1920);val requestedH=if(smoke)1080 else minOf(1080,display?.height()?:1080);val win=glfwCreateWindow(requestedW,requestedH,"Ember Abyss • AI Studio Windows",0,0);check(win!=0L){"Could not create OpenGL window"}
    glfwMakeContextCurrent(win);GL.createCapabilities();glfwSwapInterval(if(smoke)0 else 1);glfwSetWindowSizeLimits(win,960,540,GLFW_DONT_CARE,GLFW_DONT_CARE)
    println("Native OpenGL: "+glGetString(GL_RENDERER)+" / "+glGetString(GL_VERSION))
    val renderer=EmberRenderer(sim){snapshot=it};renderer.onSurfaceCreated()
    val hud=DesktopHud();val fwBuf=IntArray(1);val fhBuf=IntArray(1);glfwGetFramebufferSize(win,fwBuf,fhBuf);var fbw=fwBuf[0].coerceAtLeast(1);var fbh=fhBuf[0].coerceAtLeast(1)
    renderer.onSurfaceChanged(fbw,fbh)
    glfwSetFramebufferSizeCallback(win){_,w,h->if(w>0&&h>0){fbw=w;fbh=h;renderer.onSurfaceChanged(w,h)}}
    var lastX=0.0;var lastY=0.0;var firstMouse=true;var grabbed=false;var focused=true;var hover=0;var blockFire=true;var fullscreen=false;var windowWidth=requestedW;var windowHeight=requestedH;var windowX=80;var windowY=80;var resolutionIndex=1;var sheet=0;var workshopMessage="";var synergyPage=0;sim.desktopMomentum=true
    fun mouseCapture(value:Boolean){if(grabbed==value)return;grabbed=value;firstMouse=true;blockFire=true;sim.input.pendingYawDelta=0f;sim.input.pendingPitchDelta=0f;glfwSetInputMode(win,GLFW_CURSOR,if(value)GLFW_CURSOR_DISABLED else GLFW_CURSOR_NORMAL);if(glfwRawMouseMotionSupported())glfwSetInputMode(win,GLFW_RAW_MOUSE_MOTION,if(value)GLFW_TRUE else GLFW_FALSE)}
        fun layoutMode()=if(sheet>0)sheet else when(sim.mode){GameMode.MENU,GameMode.OPTIONS,GameMode.CODEX->1;GameMode.PAUSED->if(sim.stageCleared)5 else 2;GameMode.CHOICE->3;GameMode.DEAD->4;else->0}
    val ww=IntArray(1);val wh=IntArray(1)
    fun buttonAt(x:Double,y:Double):Int{glfwGetWindowSize(win,ww,wh);return DesktopRules.buttonAt(ww[0],wh[0],x,y,layoutMode())}
    glfwSetCursorPosCallback(win){_,x,y->if(grabbed&&focused){if(!firstMouse){sim.input.pendingYawDelta+=DesktopRules.lookDelta(x-lastX);sim.input.pendingPitchDelta+=DesktopRules.lookDelta(y-lastY)};lastX=x;lastY=y;firstMouse=false}else{hover=buttonAt(x,y)}}
    glfwSetWindowFocusCallback(win){_,f->focused=f;if(!f){mouseCapture(false);sim.input.firing=false;sim.input.jumpPressed=false;sim.input.dashPressed=false;sim.input.ultPressed=false;sim.input.bellPressed=false;sim.input.altFirePressed=false;if(sim.mode==GameMode.PLAYING)sim.mode=GameMode.PAUSED};firstMouse=true;blockFire=true}
    fun toggleFullscreen(){val monitor=glfwGetPrimaryMonitor();val mode=glfwGetVideoMode(monitor)?:return
        if(!fullscreen){glfwGetWindowSize(win,ww,wh);windowWidth=ww[0];windowHeight=wh[0];glfwGetWindowPos(win,ww,wh);windowX=ww[0];windowY=wh[0];glfwSetWindowMonitor(win,monitor,0,0,mode.width(),mode.height(),mode.refreshRate())}
        else glfwSetWindowMonitor(win,0L,windowX,windowY,windowWidth,windowHeight,GLFW_DONT_CARE)
        fullscreen=!fullscreen;firstMouse=true;blockFire=true}
    fun nextResolution(){if(fullscreen)toggleFullscreen();val sizes=listOf(1280 to 720,1600 to 900,1920 to 1080,2560 to 1440,3840 to 2160);val mode=glfwGetVideoMode(glfwGetPrimaryMonitor());val valid=sizes.filter{it.first<=(mode?.width()?:1920)&&it.second<=(mode?.height()?:1080)}.ifEmpty{listOf(1280 to 720)};resolutionIndex=(resolutionIndex+1)%valid.size;val size=valid[resolutionIndex];glfwSetWindowSize(win,size.first,size.second);blockFire=true;firstMouse=true}
    var lastMode=GameMode.MENU
    fun saveSettings(){profile=profile.copy(settings=sim.settings);store.save(profile)}
    lateinit var click:(Int)->Unit
    fun keyPress(key:Int,action:Int=GLFW_PRESS){
        if(action==GLFW_PRESS&&key==GLFW_KEY_F5&&(sim.mode==GameMode.MENU||sim.mode==GameMode.PAUSED)){sheet=if(sheet==6)0 else 6;return}
        if(action==GLFW_PRESS&&key==GLFW_KEY_F8&&sim.mode==GameMode.MENU){sheet=if(sheet==7)0 else 7;return}
        if(action==GLFW_PRESS&&layoutMode()>0){
            val buttons=DesktopRules.buttons(layoutMode())
            if(key==GLFW_KEY_TAB||key==GLFW_KEY_UP||key==GLFW_KEY_DOWN){val i=buttons.indexOfFirst{it.id()==hover};if(buttons.isNotEmpty())hover=buttons[(if(key==GLFW_KEY_UP){if(i<0)buttons.lastIndex else (i-1+buttons.size)%buttons.size}else (i+1)%buttons.size)].id();return}
            if(key==GLFW_KEY_ENTER&&hover>0){val selected=hover;click(selected);return}
        }
        if(sheet>0){if(action==GLFW_PRESS&&key==GLFW_KEY_ESCAPE){sheet=when(sheet){11->7;12->11;else->0};hover=0};return}
        if(action==GLFW_PRESS)when(key){
            GLFW_KEY_ENTER->when(sim.mode){GameMode.MENU->{sheet=9;sim.settings=sim.settings.copy(endlessMode=false);hover=0};GameMode.DEAD->{saveSettings();if(!profile.introSeen){profile=store.markIntroSeen(profile);sim.startIntroCutscene(true)}else sim.startRun()};GameMode.PAUSED->if(sim.stageCleared){sim.advanceToNextStage();saveSettings()};GameMode.CUTSCENE_INTRO,GameMode.CUTSCENE_BOSS->sim.skipCutscene();else->Unit}
            GLFW_KEY_ESCAPE->when(sim.mode){GameMode.PLAYING->sim.mode=GameMode.PAUSED;GameMode.PAUSED->if(!sim.stageCleared)sim.mode=GameMode.PLAYING;GameMode.MENU->{sheet=10;hover=0};else->sim.skipCutscene()}
            GLFW_KEY_M->if(sim.mode==GameMode.PAUSED||sim.mode==GameMode.DEAD)sim.mode=GameMode.MENU
            GLFW_KEY_SPACE->if(sim.mode==GameMode.PLAYING)sim.input.jumpPressed=true
            GLFW_KEY_LEFT_SHIFT->if(sim.mode==GameMode.PLAYING)sim.input.dashPressed=true
            GLFW_KEY_E->if(sim.mode==GameMode.PLAYING)sim.input.ultPressed=true
            GLFW_KEY_B->if(sim.mode==GameMode.PLAYING)sim.input.bellPressed=true
            GLFW_KEY_R->if(sim.mode==GameMode.CHOICE)sim.rerollChoices() else if(sim.mode==GameMode.PAUSED&&sim.stageCleared)sim.startRun(true)
            GLFW_KEY_1,GLFW_KEY_2,GLFW_KEY_3->if(sim.mode==GameMode.CHOICE)snapshot.choices.getOrNull(key-GLFW_KEY_1)?.let(sim::selectChoice)
            GLFW_KEY_F11->toggleFullscreen();GLFW_KEY_F6->nextResolution();GLFW_KEY_F7->{sim.settings=sim.settings.copy(sensitivity=if(sim.settings.sensitivity>=2f).25f else sim.settings.sensitivity+.25f);saveSettings()};GLFW_KEY_F9->{sim.desktopMomentum=!sim.desktopMomentum};GLFW_KEY_F1->{sim.settings=sim.settings.copy(autoFire=!sim.settings.autoFire);saveSettings()}
            GLFW_KEY_F2->{val q=QualityPreset.entries;sim.settings=sim.settings.copy(quality=q[(sim.settings.quality.ordinal+1)%q.size]);saveSettings()}
            GLFW_KEY_F3->if(sim.mode==GameMode.MENU){sim.settings=sim.settings.copy(endlessMode=!sim.settings.endlessMode);saveSettings()};GLFW_KEY_F4->if(sim.mode==GameMode.MENU){sim.settings=sim.settings.copy(selectedWeaponId=(sim.settings.selectedWeaponId+1)%WeaponDef.entries.size);saveSettings()}
            GLFW_KEY_LEFT,GLFW_KEY_RIGHT->if(sim.mode==GameMode.MENU){val st=CampaignStage.entries;val i=(sim.settings.selectedStageId+if(key==GLFW_KEY_RIGHT)1 else st.size-1)%st.size;if(profile.isStageUnlocked(st[i]))sim.settings=sim.settings.copy(selectedStageId=i)}
            GLFW_KEY_UP,GLFW_KEY_DOWN->if(sim.mode==GameMode.MENU){val cl=PlayerClass.entries;val pc=cl[(sim.settings.selectedClass.ordinal+if(key==GLFW_KEY_UP)1 else cl.size-1)%cl.size];sim.settings=sim.settings.copy(selectedClass=pc)}
        }
    }
            click={id:Int->hover=0;when(id){
        15->if(sim.mode==GameMode.MENU||sim.mode==GameMode.PAUSED)sheet=6
        16->if(sim.mode==GameMode.MENU)sheet=7
        29->sheet=when(sheet){11->7;12->11;else->0}
        30->if(sim.mode==GameMode.MENU){sheet=8;workshopMessage=""}
        in 20..27->if(sheet==6){val s=sim.settings;sim.settings=when(id){20->s.copy(aimAssist=!s.aimAssist);21->s.copy(autoFire=!s.autoFire);22->s.copy(motionBlurEnabled=!s.motionBlurEnabled);23->s.copy(dofEnabled=!s.dofEnabled);24->s.copy(hdrEnabled=!s.hdrEnabled);25->s.copy(autoResolution=!s.autoResolution);26->s.copy(baseFovDeg=when{ s.baseFovDeg<84f->90f;s.baseFovDeg<100f->104f;s.baseFovDeg<115f->120f;else->80f });else->s.copy(reducedShake=!s.reducedShake)};saveSettings()}
        in 40..48->if(sheet==8&&sim.mode==GameMode.MENU){MetaUpgrade.entries.getOrNull(id-40)?.let{u->store.purchaseMetaUpgrade(profile.copy(settings=sim.settings),u).fold(onSuccess={profile=it;sim.metaRanks=profile.metaRanks;workshopMessage="Odblokowano rangę: "+u.title},onFailure={workshopMessage=it.message?:"Zakup niemożliwy"})}}
        93->if(sheet==11){sheet=12;synergyPage=0}
        94,95->if(sheet==12){val total=(SynergyDef.entries.size+3)/4;synergyPage=(synergyPage+(if(id==95)1 else total-1))%total}
        in 80..91->if(sheet==11&&sim.mode==GameMode.MENU){WeaponDef.entries.getOrNull(id-80)?.let{wep->sim.settings=sim.settings.copy(selectedWeaponId=wep.id);saveSettings();workshopMessage=""}}
        92->if(sheet==11&&sim.mode==GameMode.MENU){ForgedRune.entries.firstOrNull{it.targetWeapon==sim.settings.effectiveWeapon()}?.let{rune->store.forgeRune(profile.copy(settings=sim.settings),rune).fold(onSuccess={profile=it;sim.forgedRunes=profile.forgedRunes;workshopMessage="Przekuto: "+rune.title},onFailure={workshopMessage=it.message?:"Zakup niemożliwy"})}}
        52->if(sim.mode==GameMode.MENU){sim.settings=sim.settings.copy(endlessMode=true);saveSettings();if(!profile.introSeen){profile=store.markIntroSeen(profile);sim.startIntroCutscene(true)}else sim.startRun()}
        53->if(sim.mode==GameMode.MENU)sheet=10
        54->if(sheet==10){saveSettings();glfwSetWindowShouldClose(win,true)}
        31,32->if(sheet==7){val classes=PlayerClass.entries;val c=classes[(sim.settings.selectedClass.ordinal+if(id==32)1 else classes.size-1)%classes.size];sim.settings=sim.settings.copy(selectedClass=c,selectedWeaponId=c.defaultWeapon.ordinal);saveSettings()}
        in 60..68->if(sheet==9){val stage=CampaignStage.entries.getOrNull(id-60);if(stage!=null&&profile.isStageUnlocked(stage)){sim.settings=sim.settings.copy(selectedStageId=stage.id);saveSettings()}}
        69->if(sheet==9&&profile.isStageUnlocked(sim.settings.effectiveStage())){sim.settings=sim.settings.copy(endlessMode=false);saveSettings();if(!profile.introSeen){profile=store.markIntroSeen(profile);sim.startIntroCutscene(true)}else sim.startRun()}
        1->if(sim.mode==GameMode.PAUSED&&!sim.stageCleared)keyPress(GLFW_KEY_ESCAPE) else keyPress(GLFW_KEY_ENTER);2->keyPress(GLFW_KEY_RIGHT);3->keyPress(GLFW_KEY_UP);4->if(sheet==7){sheet=11;workshopMessage=""}else{sim.settings=sim.settings.copy(selectedWeaponId=(sim.settings.selectedWeaponId+1)%WeaponDef.entries.size);saveSettings()};5->{val q=QualityPreset.entries;sim.settings=sim.settings.copy(quality=q[(sim.settings.quality.ordinal+1)%q.size]);saveSettings()};6->keyPress(GLFW_KEY_F3);7->toggleFullscreen();17->nextResolution();8->{sim.settings=sim.settings.copy(sensitivity=if(sim.settings.sensitivity>=2f).25f else sim.settings.sensitivity+.25f);saveSettings()};9->{sim.desktopMomentum=!sim.desktopMomentum};10->keyPress(GLFW_KEY_M);11,12,13->keyPress(GLFW_KEY_1+id-11);14->keyPress(GLFW_KEY_R)};blockFire=true;hover=0}
    glfwSetKeyCallback(win){_,key,_,action,_->keyPress(key,action)}
    val mx=DoubleArray(1);val my=DoubleArray(1)
    glfwSetMouseButtonCallback(win){_,button,action,_->if(action==GLFW_PRESS&&focused){if(sim.mode==GameMode.PLAYING&&grabbed){if(button==GLFW_MOUSE_BUTTON_RIGHT&&!blockFire)sim.input.altFirePressed=true}else if(button==GLFW_MOUSE_BUTTON_LEFT){glfwGetCursorPos(win,mx,my);click(buttonAt(mx[0],my[0]))}}}
    glfwSetScrollCallback(win){_,_,y->if(sim.mode==GameMode.MENU&&y!=0.0)keyPress(GLFW_KEY_F4)}
    try {
        if(!smoke)audio.start()
        var frames=0;val start=System.nanoTime()
        while(!glfwWindowShouldClose(win)) {
            glfwPollEvents()
            if(sim.mode!=lastMode){sheet=0;lastMode=sim.mode;mouseCapture(sim.mode==GameMode.PLAYING&&focused);audio.setPaused(sim.mode==GameMode.PAUSED||sim.mode==GameMode.CHOICE)}
            if(sim.mode==GameMode.PLAYING){
                fun held(k:Int)=if(glfwGetKey(win,k)==GLFW_PRESS)1f else 0f
                sim.input.moveX=held(GLFW_KEY_D)-held(GLFW_KEY_A);sim.input.moveY=held(GLFW_KEY_W)-held(GLFW_KEY_S);if(glfwGetMouseButton(win,GLFW_MOUSE_BUTTON_LEFT)!=GLFW_PRESS&&glfwGetMouseButton(win,GLFW_MOUSE_BUTTON_RIGHT)!=GLFW_PRESS)blockFire=false;sim.input.firing=focused&&!blockFire&&glfwGetMouseButton(win,GLFW_MOUSE_BUTTON_LEFT)==GLFW_PRESS;if(!focused){sim.input.moveX=0f;sim.input.moveY=0f}
            }else{sim.input.moveX=0f;sim.input.moveY=0f;sim.input.firing=false}
            if(smoke&&frames==40){click(15);check(sheet==6);val before=sim.settings.aimAssist;click(20);check(sim.settings.aimAssist!=before&&store.loadOrDetect().settings.aimAssist!=before);click(20);check(sim.settings.aimAssist==before&&store.loadOrDetect().settings.aimAssist==before)}
            if(smoke&&frames==60){click(29);click(16);check(sheet==7);val old=sim.settings.selectedClass;click(32);check(sim.settings.selectedClass!=old&&store.loadOrDetect().settings.selectedClass==sim.settings.selectedClass);click(31);check(sim.settings.selectedClass==old)}
            if(smoke&&frames==67){click(4);check(sheet==11);click(80);check(sim.settings.effectiveWeapon()==WeaponDef.RELIC_RIFLE);click(92);check(!profile.isRuneForged(ForgedRune.EMBER_TYPHOON));profile=profile.copy(ashShards=100);click(92);check(profile.isRuneForged(ForgedRune.EMBER_TYPHOON)&&profile.ashShards==30&&store.loadOrDetect().isRuneForged(ForgedRune.EMBER_TYPHOON));click(92);check(profile.ashShards==30);click(90);check(sim.settings.effectiveWeapon()==WeaponDef.AETHER_COMPASS&&store.loadOrDetect().settings.selectedWeaponId==10);click(91);check(sim.settings.effectiveWeapon()==WeaponDef.FROST_HOURGLASS&&store.loadOrDetect().settings.selectedWeaponId==11)}
            if(smoke&&frames==70){click(93);check(sheet==12);click(95);check(synergyPage==1);click(94);check(synergyPage==0);click(94);check(synergyPage==(SynergyDef.entries.size+3)/4-1)}
            if(smoke&&frames==75){click(29);check(sheet==11);click(29);check(sheet==7);click(30);check(sheet==8);val before=profile.copy(ashShards=100,metaRanks=emptyMap());profile=before;click(40);check(profile.ashShards==60&&profile.metaRank(MetaUpgrade.EMBER_POWER)==1);val disk=store.loadOrDetect();check(disk.ashShards==60&&disk.metaRank(MetaUpgrade.EMBER_POWER)==1);click(41);check(profile.ashShards==15&&profile.metaRank(MetaUpgrade.RITUAL_HASTE)==1);click(42);check(profile.ashShards==15&&profile.metaRank(MetaUpgrade.WARD_SHELL)==0)}
            if(smoke&&frames==90){click(29);check(sheet==0);keyPress(GLFW_KEY_TAB);check(hover==1);keyPress(GLFW_KEY_ENTER);check(sheet==9);val stage=sim.settings.selectedStageId;click(68);check(sim.settings.selectedStageId==stage);click(60);check(sim.settings.selectedStageId==CampaignStage.entries[0].id)}
            if(smoke&&frames==100){click(29);click(53);check(sheet==10);keyPress(GLFW_KEY_ESCAPE);check(sheet==0);click(1);check(sheet==9);profile=store.markIntroSeen(profile);sim.settings=sim.settings.copy(selectedWeaponId=if("--smoke-frost" in args)11 else 10);click(69);check(!sim.settings.endlessMode&&(sim.mode==GameMode.PLAYING||sim.mode==GameMode.FLY_IN));sim.input.moveY=1f}
            if(smoke&&frames>100&&sim.mode==GameMode.PLAYING){sim.input.moveX=.35f;sim.input.firing=true}
            renderer.onDrawFrame()
            hud.draw(snapshot,sim.settings,profile,fbw,fbh,hover,hypot(sim.vx,sim.vz),sim.desktopMomentum,sheet,workshopMessage,synergyPage,force=smoke&&(frames==20||frames==50||frames==65||frames==69||frames==73||frames==80||frames==95||frames==500))
            if(smoke&&frames in listOf(20,50,65,69,73,80,95)){
                val buffer=BufferUtils.createByteBuffer(fbw*fbh*4);glReadPixels(0,0,fbw,fbh,GL_RGBA,GL_UNSIGNED_BYTE,buffer)
                val img=BufferedImage(fbw,fbh,BufferedImage.TYPE_INT_RGB)
                for(y in 0 until fbh)for(x in 0 until fbw){val i=(y*fbw+x)*4;img.setRGB(x,fbh-1-y,((buffer.get(i).toInt() and 255) shl 16)or((buffer.get(i+1).toInt() and 255) shl 8)or(buffer.get(i+2).toInt() and 255))}
                ImageIO.write(img,"png",File(folder,"native-sheet-"+frames+".png"))
            }
            if(smoke&&frames==500){
                val buffer=BufferUtils.createByteBuffer(fbw*fbh*4);glReadPixels(0,0,fbw,fbh,GL_RGBA,GL_UNSIGNED_BYTE,buffer)
                val img=BufferedImage(fbw,fbh,BufferedImage.TYPE_INT_RGB)
                var colored=0
                for(y in 0 until fbh)for(x in 0 until fbw){val i=(y*fbw+x)*4;val r=buffer.get(i).toInt() and 255;val g=buffer.get(i+1).toInt() and 255;val b=buffer.get(i+2).toInt() and 255;if(maxOf(r,g,b)>40)colored++;img.setRGB(x,fbh-1-y,(r shl 16)or(g shl 8)or b)}
                ImageIO.write(img,"png",File(folder,"native-desktop.png"))
                check(colored>fbw*fbh/100){"Blank render: "+colored}
                check(sim.mode==GameMode.PLAYING||sim.mode==GameMode.FLY_IN){"Unexpected mode "+sim.mode}
                val result="DESKTOP SMOKE PASS: frames=$frames, pixels=$colored, mode=${sim.mode}, time=${sim.runTime}";check(sim.runTime>1f){"Simulation did not advance"};check(store.importEmber1(store.exportEmber1(profile)).isSuccess){"Profile round-trip failed"};println(result);File(folder,"desktop-smoke-result.txt").writeText(result)
                break
            }
            if(smoke&&(System.nanoTime()-start)>120_000_000_000L)error("smoke timeout")
            glfwSwapBuffers(win);frames++
        }
    }finally{audio.stop();hud.release();renderer.release();glfwDestroyWindow(win);glfwTerminate();err.free()}
}