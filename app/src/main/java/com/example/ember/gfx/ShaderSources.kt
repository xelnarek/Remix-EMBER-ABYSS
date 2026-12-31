package com.example.ember.gfx

object ShaderSources {

    const val SHADOW_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
uniform mat4 uLightMVP;
void main() {
    gl_Position = uLightMVP * vec4(aPos, 1.0);
}
"""

    const val SHADOW_FS = """#version 300 es
precision highp float;
void main() { }
"""

    const val SKY_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
out vec2 vUv;
void main() {
    vUv = aPos.xy * 0.5 + 0.5;
    gl_Position = vec4(aPos.xy, 0.9999, 1.0);
}
"""

    const val SKY_FS = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform mat4 uInvViewProj;
uniform float uTime;
uniform float uArc; // 0 obsidian -> 0.5 ember -> 1 blood eclipse
uniform float uIsCathedral;
uniform float uActTheme; // 0 Akt I ash crypt, 1 Akt II blood forge, 2 Akt III obsidian eclipse

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

void main() {
    vec4 ndc = vec4(vUv * 2.0 - 1.0, 1.0, 1.0);
    vec4 world = uInvViewProj * ndc;
    vec3 dir = normalize(world.xyz / max(0.0001, world.w));

    float h = clamp(dir.y * 0.5 + 0.5, 0.0, 1.0);
    float act2 = smoothstep(0.5, 1.0, uActTheme) * (1.0 - smoothstep(1.2, 1.8, uActTheme));
    float act3 = smoothstep(1.3, 2.0, uActTheme);

    // Distinct sky palettes per Campaign Act (Akt I ash crypt / Akt II blood forge / Akt III silver eclipse)
    vec3 actLowBase = mix(vec3(0.032, 0.038, 0.048), vec3(0.088, 0.026, 0.018), act2);
    actLowBase = mix(actLowBase, vec3(0.016, 0.022, 0.038), act3);
    vec3 actHighBase = mix(vec3(0.004, 0.006, 0.010), vec3(0.014, 0.005, 0.005), act2);
    actHighBase = mix(actHighBase, vec3(0.002, 0.004, 0.012), act3);

    vec3 coldLow = mix(actLowBase, actLowBase * 0.88, uIsCathedral);
    vec3 coldHigh = actHighBase;
    vec3 emberLow = mix(vec3(0.056, 0.030, 0.026), vec3(0.118, 0.034, 0.016), act2);
    emberLow = mix(emberLow, vec3(0.028, 0.022, 0.042), act3);
    vec3 emberHigh = mix(vec3(0.006, 0.005, 0.008), vec3(0.018, 0.005, 0.006), act2);
    emberHigh = mix(emberHigh, vec3(0.004, 0.004, 0.014), act3);
    vec3 bloodLow = mix(vec3(0.088, 0.016, 0.018), vec3(0.145, 0.020, 0.014), act2);
    bloodLow = mix(bloodLow, vec3(0.072, 0.014, 0.028), act3);
    vec3 bloodHigh = mix(vec3(0.010, 0.003, 0.005), vec3(0.018, 0.003, 0.004), act2);
    bloodHigh = mix(bloodHigh, vec3(0.006, 0.004, 0.012), act3);

    vec3 lowCol = uArc < 0.5
        ? mix(coldLow, emberLow, uArc * 2.0)
        : mix(emberLow, bloodLow, (uArc - 0.5) * 2.0);
    vec3 highCol = uArc < 0.5
        ? mix(coldHigh, emberHigh, uArc * 2.0)
        : mix(emberHigh, bloodHigh, (uArc - 0.5) * 2.0);

    vec3 col = mix(lowCol, highCol, pow(max(h, 0.0001), 0.38));

    // Sparse faint cold stars pierced through storm clouds (brighter in Akt III eclipse)
    float starGrid1 = hash(floor(dir.xz * 260.0 + dir.y * 140.0));
    float star1 = step(0.9974 - act3 * 0.0012, starGrid1) * (0.4 + 0.6 * sin(uTime * 1.1 + starGrid1 * 90.0));
    float starGrid2 = hash(floor(dir.xy * 210.0 - dir.z * 110.0));
    float star2 = step(0.9986, starGrid2);
    float starMask = smoothstep(0.56, 0.80, h);
    col += mix(vec3(0.76, 0.80, 0.88), vec3(0.84, 0.90, 1.05), act3) * star1 * starMask * (0.42 + act3 * 0.28);
    col += vec3(0.68, 0.52, 0.48) * star2 * starMask * 0.30;

    // Heavy drifting ash & storm cloud strata
    float neb1 = sin(dir.x * 4.4 + dir.z * 3.1 + uTime * 0.042) * cos(dir.y * 6.8 - dir.x * 3.5 - uTime * 0.025);
    float neb2 = sin(dir.x * 9.8 - dir.z * 6.4 - uTime * 0.065) * sin(dir.y * 10.6 + dir.z * 5.8 + uTime * 0.036);
    float nebMask1 = smoothstep(0.06, 0.86, neb1 * 0.5 + 0.5) * smoothstep(0.20, 0.78, h);
    float nebMask2 = smoothstep(0.26, 0.90, neb2 * 0.5 + 0.5) * smoothstep(0.24, 0.82, h);
    vec3 nebActA = mix(vec3(0.044, 0.050, 0.062), vec3(0.088, 0.024, 0.016), act2);
    nebActA = mix(nebActA, vec3(0.026, 0.034, 0.058), act3);
    vec3 nebColA = mix(nebActA, vec3(0.072, 0.018, 0.020), uArc);
    vec3 nebColB = mix(vec3(0.028, 0.030, 0.036), vec3(0.052, 0.020, 0.018), uArc);
    col += nebColA * nebMask1 * 0.78 + nebColB * nebMask2 * 0.50;

    // Ominous bleeding eclipse with Act-shifted corona & elevation
    vec3 sunDir = normalize(mix(vec3(0.22, 0.36, -0.91), vec3(-0.18, 0.44, -0.88), act3));
    float d = dot(dir, sunDir);
    float eclipseEdge = mix(0.9862, 0.9825, act3);
    float distEdge = d - eclipseEdge;

    float discMask = smoothstep(eclipseEdge - 0.0012, eclipseEdge + 0.0015, d);
    col *= (1.0 - discMask * 0.985);

    float angle = atan(dir.y - sunDir.y, dir.x - sunDir.x);
    float wispA = sin(angle * 3.0 + uTime * 0.16) * 0.5 + 0.5;
    float wispB = sin(angle * 7.0 - uTime * 0.28 + sin(angle * 2.0) * 1.4) * 0.5 + 0.5;
    float wispC = cos(angle * 13.0 + uTime * 0.11) * 0.5 + 0.5;
    float organicCorona = mix(0.45, 1.35, wispA * 0.52 + wispB * 0.33 + wispC * 0.15);

    float thinRing = exp(-abs(distEdge) * 920.0) * (0.72 + 0.28 * wispB);
    float innerRim = exp(-abs(distEdge - 0.0010) * 1650.0);
    float bleedHalo = exp(-max(0.0, -distEdge) * 52.0) * (1.0 - discMask) * organicCorona;
    float wideSmear = exp(-max(0.0, -distEdge) * 18.0) * (1.0 - discMask) * (0.4 + 0.6 * wispA);

    vec3 ringBase = mix(vec3(1.18, 0.98, 0.84), vec3(1.48, 0.52, 0.18), act2);
    ringBase = mix(ringBase, vec3(0.92, 1.04, 1.32), act3);
    vec3 ringCore = mix(ringBase, vec3(1.55, 0.22, 0.16), uArc);
    vec3 haloBase = mix(vec3(0.32, 0.14, 0.12), vec3(0.54, 0.16, 0.08), act2);
    haloBase = mix(haloBase, vec3(0.18, 0.24, 0.42), act3);
    vec3 haloCol = mix(haloBase, vec3(0.58, 0.06, 0.07), uArc);
    col += ringCore * (thinRing * 0.95 + innerRim * 0.45);
    col += haloCol * bleedHalo * 0.38;
    col += mix(vec3(0.14, 0.04, 0.04), vec3(0.08, 0.08, 0.16), act3) * wideSmear * (0.38 + uArc * 0.42);

    // Faint vertical wound-slit opening only as terror deepens
    float slit = exp(-pow(max(abs(dir.x - sunDir.x) * 120.0, 0.0001), 2.0)) * smoothstep(eclipseEdge + 0.002, eclipseEdge + 0.008, d);
    col += mix(vec3(0.65, 0.14, 0.10), vec3(1.45, 0.14, 0.12), uArc) * slit * (0.14 + uArc * 0.72);

    // Distant muted storm flash
    float flash = pow(max(0.0001, sin(uTime * 1.45 + sin(uTime * 3.3))), 34.0) * (0.18 + uArc * 0.65);
    col += mix(vec3(0.16, 0.18, 0.24), vec3(0.32, 0.05, 0.06), uArc) * flash * smoothstep(0.22, 0.78, h) * 0.45;

    // Dense cold mist band clinging to the horizon
    float band = exp(-abs(dir.y) * 7.8);
    col += lowCol * band * 1.25;

    // Sparse drifting ash / forge embers rising near the horizon
    float emberGrid = hash(floor(vec2(atan(dir.z, dir.x) * 62.0, dir.y * 30.0 - uTime * (1.6 + act2 * 0.9))));
    float emberSpeck = step(0.9972 - act2 * 0.0014, emberGrid) * exp(-max(0.0, dir.y) * 10.0) * smoothstep(-0.08, 0.02, dir.y);
    vec3 speckCol = mix(vec3(0.75, 0.68, 0.60), vec3(1.25, 0.42, 0.14), act2);
    speckCol = mix(speckCol, vec3(0.68, 0.78, 0.96), act3);
    col += mix(speckCol, vec3(1.15, 0.34, 0.16), uArc) * emberSpeck * 0.42;

    fragColor = vec4(col, 1.0);
}
"""

    const val FLOOR_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat4 uLightMVP;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out vec4 vShadowCoord;

void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    vShadowCoord = uLightMVP * wp;
    gl_Position = uViewProj * wp;
}
"""

    const val FLOOR_FS = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in vec4 vShadowCoord;
out vec4 fragColor;

uniform sampler2D uAlbedo;
uniform sampler2D uNormalHeight;
uniform sampler2D uRoughness;
uniform sampler2D uDetailNormal;
uniform sampler2D uShadowMap;

uniform vec3 uCamPos;
uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform vec3 uFogColor;
uniform float uTime;
uniform float uArc;
uniform float uActTheme;
uniform float uArenaRadius;
uniform int uParallaxSteps;
uniform int uUseShadow;
uniform float uShadowSize;

uniform vec4 uRipples[4];      // xy = pos, z = radius, w = strength
uniform vec3 uRippleColors[4];
uniform vec4 uDecals[16];      // xy = pos, z = radius, w = alpha
uniform float uDecalKinds[16]; // 0 scorch, 1 elite ring, 2 ult seal
uniform vec4 uDynLightPos[3];  // xyz = pos, w = radius
uniform vec4 uDynLightCol[3];  // rgb = HDR color, w = intensity factor

float sampleShadow(vec4 sc, float ndl) {
    if (uUseShadow == 0) return 1.0;
    vec3 proj = sc.xyz / max(0.0001, sc.w);
    proj = proj * 0.5 + 0.5;
    if (proj.z > 1.0 || proj.x < 0.0 || proj.x > 1.0 || proj.y < 0.0 || proj.y > 1.0) return 1.0;
    float bias = max(0.0028 * (1.0 - ndl), 0.0011);
    float texel = 1.0 / max(1.0, uShadowSize);
    float s = 0.0;
    // Soft 9-tap 3x3 PCF filter for crisp, artifact-free cathedral & enemy shadows
    for (int oy = -1; oy <= 1; oy++) {
        for (int ox = -1; ox <= 1; ox++) {
            float d = texture(uShadowMap, proj.xy + vec2(float(ox), float(oy)) * texel * 1.35).r;
            s += (proj.z - bias > d) ? 0.0 : 1.0;
        }
    }
    return s / 9.0;
}

void main() {
    vec3 toCam = uCamPos - vWorldPos;
    float dist = length(toCam);
    vec3 V = toCam / max(0.0001, dist);
    vec3 N0 = normalize(vNormal);

    // Distance-culled Steep Parallax Occlusion Mapping (huge FPS win on distant tiles!)
    vec2 uv = vWorldPos.xz * 0.16;
    if (N0.y > 0.6 && uParallaxSteps > 1 && dist < 17.0) {
        int steps = dist < 9.0 ? uParallaxSteps : max(2, uParallaxSteps / 2);
        vec2 pDir = V.xz / max(0.32, V.y);
        float layerDepth = 1.0 / float(steps);
        float curDepth = 0.0;
        vec2 dUv = pDir * 0.042 * layerDepth;
        vec2 curUv = uv;
        float h = 1.0 - texture(uNormalHeight, curUv).a;
        for (int i = 0; i < 6; i++) {
            if (i >= steps || curDepth >= h) break;
            curUv -= dUv;
            h = 1.0 - texture(uNormalHeight, curUv).a;
            curDepth += layerDepth;
        }
        uv = curUv;
    }

    // Linearize sRGB albedo -> kills washed-out pale grey-blue floor completely!
    vec3 albedo = pow(max(texture(uAlbedo, uv).rgb, vec3(0.0001)), vec3(2.2));
    vec3 nSample = texture(uNormalHeight, uv).rgb * 2.0 - 1.0;
    vec3 dSample = texture(uDetailNormal, vWorldPos.xz * 1.15).rgb * 2.0 - 1.0;
    vec3 roughData = texture(uRoughness, uv).rgb;
    float roughness = clamp(roughData.r, 0.08, 0.95);
    float crackMask = roughData.g;
    float ao = mix(0.28, 1.0, roughData.b);

    vec3 N = normalize(vec3(
        nSample.x * 0.92 + dSample.x * 0.36,
        1.0,
        nSample.y * 0.92 + dSample.y * 0.36
    ));
    if (N0.y < 0.6) N = N0;

    // Sharp wet-obsidian PBR GGX-inspired lighting
    vec3 L = normalize(uLightDir);
    vec3 H = normalize(L + V);
    float ndl = max(dot(N, L), 0.0);
    float ndv = clamp(dot(N, V), 0.02, 0.9999);
    float ndh = max(dot(N, H), 0.0001);
    float specPow = mix(112.0, 14.0, roughness * roughness);
    float spec = pow(ndh, specPow) * mix(1.65, 0.14, roughness);
    float fresnel = pow(max(1.0 - ndv, 0.0001), 4.2);
    float shadow = sampleShadow(vShadowCoord, ndl);

    // Cool patinated basalt, deep violet-charcoal shadows & crisp wet-obsidian puddle reflections
    float act2 = smoothstep(0.5, 1.0, uActTheme) * (1.0 - smoothstep(1.2, 1.8, uActTheme));
    float act3 = smoothstep(1.3, 2.0, uActTheme);
    vec3 envSky = mix(vec3(0.056, 0.068, 0.092), vec3(0.088, 0.044, 0.040), act2);
    envSky = mix(envSky, vec3(0.048, 0.046, 0.086), act3);
    envSky = mix(envSky, vec3(0.096, 0.032, 0.042), uArc);
    vec3 envWarm = mix(vec3(0.072, 0.034, 0.024), vec3(0.115, 0.032, 0.020), act2);
    envWarm = mix(envWarm, vec3(0.054, 0.026, 0.064), act3);
    vec3 stoneTint = mix(albedo * vec3(0.68, 0.66, 0.72), vec3(0.068, 0.064, 0.078), 0.24);
    vec3 ambient = stoneTint * (0.24 + envSky * 0.92) * ao;
    vec3 diffuse = stoneTint * uLightColor * ndl * mix(0.22, 0.96, shadow) * 0.96;
    float puddleWet = smoothstep(0.38, 0.08, roughness);
    vec3 R = reflect(-V, N);
    float skyRefl = smoothstep(-0.08, 0.48, R.y);
    vec3 sunDir = normalize(mix(vec3(0.22, 0.36, -0.91), vec3(-0.18, 0.44, -0.88), act3));
    float eclipseGlint = pow(max(dot(R, sunDir), 0.0), 42.0);
    vec3 glintTint = mix(vec3(0.82, 0.68, 0.56), vec3(1.05, 0.44, 0.18), act2);
    glintTint = mix(glintTint, vec3(0.76, 0.84, 1.12), act3);
    glintTint = mix(glintTint, vec3(1.02, 0.18, 0.16), uArc);
    vec3 puddleEnv = mix(envWarm, envSky * 1.55, skyRefl) + glintTint * eclipseGlint * 0.34;
    vec3 specular = uLightColor * spec * shadow * (0.78 + puddleWet * 0.92)
                  + puddleEnv * fresnel * mix(1.32, 0.12, roughness) * (0.68 + puddleWet * 0.90);
    vec3 col = ambient + diffuse + specular;

    // Subtle blood trench staining in the southern sunken zone
    float southTrench = smoothstep(14.0, 28.0, vWorldPos.z) * smoothstep(26.0, 6.0, abs(vWorldPos.x));
    col = mix(col, col * vec3(1.15, 0.28, 0.26) + vec3(0.032, 0.004, 0.005), southTrench * (0.35 + 0.55 * puddleWet));

    // Real-time dynamic point lights (muzzle flashes, explosions, shrines)
    for (int i = 0; i < 3; i++) {
        if (uDynLightCol[i].w > 0.005) {
            vec3 ld = uDynLightPos[i].xyz - vWorldPos;
            float d2 = dot(ld, ld);
            float rad = max(1.0, uDynLightPos[i].w);
            float att = clamp(1.0 - d2 / (rad * rad), 0.0, 1.0);
            att = att * att / (1.0 + d2 * 0.12);
            if (att > 0.001) {
                vec3 L2 = ld * inversesqrt(max(d2, 0.0001));
                float ndl2 = max(dot(N, L2), 0.0);
                vec3 H2 = normalize(L2 + V);
                float spec2 = pow(max(dot(N, H2), 0.0001), mix(96.0, 16.0, roughness * roughness)) * mix(1.35, 0.12, roughness);
                vec3 lCol = uDynLightCol[i].rgb * att;
                col += stoneTint * lCol * ndl2 * 1.15 + lCol * spec2 * (0.65 + puddleWet * 0.90);
            }
        }
    }

    // Restrained dried-blood & dying-ember fissures inside basalt cracks
    float emberPulse = 0.42 + 0.38 * sin(uTime * 1.4 + vWorldPos.x * 0.28 + vWorldPos.z * 0.24);
    vec3 fissureCol = mix(vec3(0.38, 0.08, 0.05), vec3(0.72, 0.09, 0.06), uArc);
    col += fissureCol * crackMask * emberPulse * (0.22 + uArc * 0.28);

    // Subtle zone boundary inscriptions matching enlarged r=42 arena
    float rDist = length(vWorldPos.xz);
    float ang = atan(vWorldPos.z, vWorldPos.x);
    float edgeGlow = smoothstep(uArenaRadius - 1.15, uArenaRadius - 0.15, rDist) *
                     (1.0 - smoothstep(uArenaRadius + 0.18, uArenaRadius + 0.85, rDist));
    float innerRing = exp(-abs(rDist - 18.0) * 10.0);
    float daisRing = exp(-abs(rDist - 9.2) * 11.0);
    float compassTicks = smoothstep(0.94, 0.992, abs(cos(ang * 8.0))) * smoothstep(9.0, 18.5, rDist) * (1.0 - smoothstep(18.5, uArenaRadius - 1.0, rDist));
    float runes = 0.55 + 0.45 * sin(ang * 16.0 + uTime * 0.48);
    vec3 ringRust = mix(vec3(0.62, 0.24, 0.12), vec3(0.92, 0.14, 0.12), uArc);
    col += ringRust * edgeGlow * (0.68 + 0.38 * runes);
    col += mix(vec3(0.36, 0.14, 0.10), vec3(0.58, 0.12, 0.10), runes) * innerRing * 0.24;
    col += vec3(0.56, 0.34, 0.20) * daisRing * (0.26 + 0.12 * sin(uTime * 1.4));
    col += vec3(0.40, 0.22, 0.14) * compassTicks * 0.10;

    // Living Abyss Floor reactive ripples (Bell / ULT / Shatter)
    for (int i = 0; i < 4; i++) {
        float str = uRipples[i].w;
        if (str > 0.01) {
            float rd = length(vWorldPos.xz - uRipples[i].xy) - uRipples[i].z;
            float waveBand = exp(-rd * rd * 0.72);
            col += uRippleColors[i] * waveBand * str * 1.55;
        }
    }

    // Ring-buffered scorch / blood / ULT decals
    for (int i = 0; i < 16; i++) {
        float a = uDecals[i].w;
        if (a > 0.01) {
            vec2 dv = vWorldPos.xz - uDecals[i].xy;
            float maxR = uDecals[i].z * 1.2;
            if (abs(dv.x) < maxR && abs(dv.y) < maxR) {
                float dd = length(dv) / max(0.1, uDecals[i].z);
                if (dd < 1.2) {
                    float kind = uDecalKinds[i];
                    if (kind < 0.5) {
                        col *= mix(1.0, 0.26, smoothstep(1.0, 0.15, dd) * a * 0.9);
                    } else if (kind < 1.5) {
                        float t = (dd - 0.76) * 7.0;
                        col += vec3(0.68, 0.09, 0.08) * exp(-t * t) * a * 1.1;
                        col *= mix(1.0, 0.42, smoothstep(0.85, 0.10, dd) * a * 0.72);
                    } else {
                        float t = (dd - 0.85) * 6.0;
                        col += vec3(0.75, 0.42, 0.16) * exp(-t * t) * a * 0.85;
                    }
                }
            }
        }
    }

    // Cold slate exponential horror fog enveloping distant ruins
    float fog = 1.0 - exp(-pow(max(dist * 0.022, 0.0001), 1.52));
    col = mix(col, uFogColor, clamp(fog, 0.0, 0.95));

    fragColor = vec4(col, 1.0);
}
"""

    const val ARENA_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform float uTime;
uniform float uSwayAmount;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;

void main() {
    vec3 p = aPos;
    if (uSwayAmount > 0.001) {
        float w = aUv.y * aUv.y;
        p.z += sin(uTime * 1.9 + aPos.y * 0.65 + uModel[3][0]) * uSwayAmount * w;
        p.x += cos(uTime * 1.3 + aPos.y * 0.45) * uSwayAmount * 0.35 * w;
    }
    vec4 wp = uModel * vec4(p, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    gl_Position = uViewProj * wp;
}
"""

    const val ARENA_FS = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uAlbedo;
uniform sampler2D uNormalHeight;
uniform sampler2D uDetailNormal;
uniform vec3 uCamPos;
uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform vec3 uFogColor;
uniform vec3 uTint;
uniform vec3 uEmissive;
uniform float uMetallic;
uniform vec4 uDynLightPos[3];
uniform vec4 uDynLightCol[3];

void main() {
    vec3 N0 = normalize(vNormal);
    vec3 toCam = uCamPos - vWorldPos;
    float dist = length(toCam);
    vec3 V = toCam / max(0.0001, dist);
    vec3 L = normalize(uLightDir);

    // Linearize sRGB albedo for true forged blackened iron & dark bronze!
    vec3 alb = pow(max(texture(uAlbedo, vUv * 2.0).rgb, vec3(0.0001)), vec3(2.2));
    vec3 det = texture(uDetailNormal, vUv * 6.0).rgb * 2.0 - 1.0;
    vec3 N = normalize(N0 + det * 0.22);

    float ndl = max(dot(N, L), 0.0);
    float ndv = clamp(dot(N, V), 0.02, 0.9999);
    vec3 H = normalize(L + V);
    float spec = pow(max(dot(N, H), 0.0001), mix(24.0, 84.0, uMetallic));
    float fresnel = pow(max(1.0 - ndv, 0.0001), 3.6);

    vec3 baseCol = alb * uTint;
    float upFactor = N.y * 0.5 + 0.5;
    vec3 hemiAmb = mix(vec3(0.095, 0.065, 0.115), vec3(0.16, 0.19, 0.24), upFactor);
    float baseBounce = exp(-max(0.0, vWorldPos.y) * 0.48);
    vec3 rimCol = mix(vec3(0.24, 0.30, 0.38), vec3(0.92, 0.44, 0.18), uMetallic);
    vec3 col = baseCol * (hemiAmb + uLightColor * ndl * 1.18 + vec3(0.12, 0.045, 0.032) * baseBounce)
             + uLightColor * spec * (0.16 + uMetallic * 0.96)
             + rimCol * fresnel * (0.28 + 0.12 * upFactor)
             + uEmissive;

    // Dynamic muzzle flash & explosion lighting on gothic pillars, arches, and obelisks
    for (int i = 0; i < 3; i++) {
        if (uDynLightCol[i].w > 0.005) {
            vec3 ld = uDynLightPos[i].xyz - vWorldPos;
            float d2 = dot(ld, ld);
            float rad = max(1.0, uDynLightPos[i].w);
            float att = clamp(1.0 - d2 / (rad * rad), 0.0, 1.0);
            att = att * att / (1.0 + d2 * 0.10);
            if (att > 0.001) {
                vec3 L2 = ld * inversesqrt(max(d2, 0.0001));
                float ndl2 = max(dot(N, L2), 0.0);
                vec3 H2 = normalize(L2 + V);
                float spec2 = pow(max(dot(N, H2), 0.0001), mix(24.0, 72.0, uMetallic));
                vec3 lCol = uDynLightCol[i].rgb * att;
                col += baseCol * lCol * ndl2 * 1.15 + lCol * spec2 * (0.28 + uMetallic * 0.72);
            }
        }
    }

    float fog = 1.0 - exp(-pow(max(dist * 0.022, 0.0001), 1.55));
    col = mix(col, uFogColor, clamp(fog, 0.0, 0.93));

    fragColor = vec4(col, 1.0);
}
"""

    const val ENEMY_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform float uTime;
uniform float uPulsePhase;
uniform float uTelegraph;
uniform float uMovePhase;
uniform float uMoveSpeedNorm;
uniform float uAttackRecoil;
uniform int uEnemyArchetype;

out vec3 vWorldPos;
out vec3 vLocalPos;
out vec3 vNormal;
out vec2 vUv;

void main() {
    float breathe = 1.0 + sin(uTime * 3.8 + uPulsePhase + aPos.y * 2.2) * 0.042;
    float charge = 1.0 + uTelegraph * 0.12;
    vec3 p = aPos * breathe * charge;

    float moveAmp = clamp(uMoveSpeedNorm, 0.0, 1.5);
    float upperMask = smoothstep(-0.35, 0.95, aPos.y);
    float lowerMask = smoothstep(0.25, -0.95, aPos.y);
    float radialExt = smoothstep(0.35, 1.30, length(aPos.xz));
    float lowerTendril = smoothstep(0.22, -1.15, aPos.y);
    float extMask = clamp(radialExt * 0.65 + lowerTendril * 0.92, 0.0, 1.0);

    // Multi-frequency writhing on tentacles, hooks & outer extremities while keeping core grounded
    float writheA = sin(uTime * 4.8 + uPulsePhase + aPos.y * 3.8 + aPos.x * 4.4);
    float writheB = cos(uTime * 5.6 + uPulsePhase * 1.3 + aPos.z * 4.2 - aPos.y * 3.1);
    p.x += writheA * 0.095 * extMask * (1.0 + uTelegraph * 0.8 + moveAmp * 0.45);
    p.z += writheB * 0.095 * extMask * (1.0 + uTelegraph * 0.8 + moveAmp * 0.45);

    // Jerky Darkest Dungeon horror twitch spasms
    float twitchBurst = pow(max(sin(uTime * 7.8 + uPulsePhase * 2.3), 0.0), 6.0);
    p.x += twitchBurst * sin(uTime * 34.0 + aPos.y * 5.0) * 0.045 * (0.35 + extMask);

    // Archetype procedural locomotion kinematics
    if (uEnemyArchetype == 1) {
        // Arachnids & crawlers (Spider, Cinder Mite, Matriarch): alternating multi-leg gait
        float legMask = smoothstep(0.42, 1.18, length(aPos.xz)) * smoothstep(0.65, -0.25, aPos.y);
        float sideSign = step(0.0, aPos.x) * 3.14159;
        float zPhase = aPos.z * 2.4;
        float stride = sin(uMovePhase * 1.35 + sideSign + zPhase);
        float lift = max(0.0, cos(uMovePhase * 1.35 + sideSign + zPhase));
        p.y += lift * 0.28 * legMask * moveAmp;
        p.z += stride * 0.26 * legMask * moveAmp;
        p.y += abs(sin(uMovePhase * 1.35)) * 0.06 * moveAmp * (1.0 - legMask * 0.5);
    } else if (uEnemyArchetype == 2) {
        // Bipedal marchers & armored bruisers (Cultist, Juggernaut, Phalanx, Inquisitor, Executioner)
        float legSide = step(0.0, aPos.x) * 3.14159;
        float march = sin(uMovePhase + legSide);
        p.z += march * 0.26 * lowerMask * moveAmp;
        p.y += max(0.0, -march) * 0.14 * lowerMask * moveAmp;
        // Counter-swing arms / weapons & heavy footstep torso cadence
        float armMask = smoothstep(0.48, 1.05, abs(aPos.x)) * smoothstep(-0.25, 0.85, aPos.y);
        p.z -= march * 0.20 * armMask * moveAmp;
        p.y += abs(sin(uMovePhase)) * 0.085 * moveAmp;
    } else if (uEnemyArchetype == 3) {
        // Winged horrors (Seraph, Herald): broad sweeping wing-beats + aerial surge
        float wingMask = smoothstep(0.55, 1.75, abs(aPos.x)) * smoothstep(-0.45, 0.35, aPos.y);
        float flap = sin(uTime * 5.2 + uPulsePhase + moveAmp * 1.4);
        p.y += flap * 0.38 * wingMask * (0.65 + moveAmp * 0.5);
        p.z -= cos(uTime * 5.2 + uPulsePhase) * 0.16 * wingMask;
        p.y += sin(uTime * 3.2 + uPulsePhase) * 0.10 * (1.0 - wingMask);
    } else {
        // Hovering / tentacled casters (Squid, Oracle, Wraith, Leech, Sentinel, Sapper, Mortar, Riftweaver, Harpooner, Gatekeeper, Archon, Plague Censer)
        float hover = sin(uTime * 3.4 + uPulsePhase) * 0.09;
        p.y += hover;
        p.z -= lowerTendril * moveAmp * 0.24;
    }

    // Telegraph wind-up coil back -> Strike lunge recoil along +Z
    p.z -= uTelegraph * 0.20 * upperMask;
    p.y += uTelegraph * 0.13 * upperMask;
    p.z += uAttackRecoil * 0.52 * upperMask;
    p.y -= uAttackRecoil * 0.15 * upperMask;
    p.y -= uTelegraph * 0.06 * abs(aPos.x);

    vec4 wp = uModel * vec4(p, 1.0);
    vWorldPos = wp.xyz;
    vLocalPos = aPos;
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    gl_Position = uViewProj * wp;
}
"""

    const val ENEMY_FS = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vLocalPos;
in vec3 vNormal;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uDetailNormal;
uniform vec3 uCamPos;
uniform vec3 uLightDir;
uniform vec3 uFogColor;
uniform vec3 uBaseColor;
uniform vec3 uRimColor;
uniform float uTime;
uniform float uPulsePhase;
uniform float uHpRatio;
uniform float uHitFlash;
uniform float uDissolve;
uniform float uTelegraph;
uniform int uStatusFlags;
uniform vec4 uDynLightPos[3];
uniform vec4 uDynLightCol[3];

float hash3(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(hash3(i + vec3(0,0,0)), hash3(i + vec3(1,0,0)), f.x),
            mix(hash3(i + vec3(0,1,0)), hash3(i + vec3(1,1,0)), f.x), f.y),
        mix(mix(hash3(i + vec3(0,0,1)), hash3(i + vec3(1,0,1)), f.x),
            mix(hash3(i + vec3(0,1,1)), hash3(i + vec3(1,1,1)), f.x), f.y),
        f.z
    );
}

void main() {
    float dn = noise3(vLocalPos * 4.6);
    if (uDissolve > 0.001 && dn < uDissolve) discard;

    vec3 det = texture(uDetailNormal, vUv * 4.5).rgb * 2.0 - 1.0;
    vec3 N = normalize(vNormal + det * 0.35);
    vec3 toCam = uCamPos - vWorldPos;
    float dist = length(toCam);
    vec3 V = toCam / max(0.0001, dist);
    vec3 L = normalize(uLightDir);
    float ndl = max(dot(N, L), 0.0);
    float ndv = clamp(dot(N, V), 0.02, 0.9999);
    vec3 H = normalize(L + V);
    // Darkest Dungeon surface: inked crevices, pitted rust, bone & wet coagulated gore
    float specSharp = pow(max(dot(N, H), 0.0001), 72.0);
    float specBroad = pow(max(dot(N, H), 0.0001), 16.0);
    float rim = pow(max(1.0 - ndv, 0.0001), 3.25);

    float upFactor = N.y * 0.5 + 0.5;
    vec3 hemiAmb = mix(vec3(0.06, 0.04, 0.04), vec3(0.12, 0.14, 0.18), upFactor);
    vec3 surfaceGrain = uBaseColor * (0.68 + 0.58 * dn);
    float rustMask = smoothstep(0.55, 0.84, dn) * (1.0 - upFactor * 0.42);
    vec3 rusted = mix(surfaceGrain, vec3(0.18, 0.06, 0.032), rustMask * 0.62);

    // Wet coagulated-blood clots and oozing pustule veins
    float clotNoise = noise3(vLocalPos * 7.2 + vec3(0.0, 0.0, uTime * 0.06));
    float clotMask = smoothstep(0.58, 0.80, clotNoise);
    rusted = mix(rusted, vec3(0.14, 0.012, 0.015), clotMask * 0.78);

    // Deep graphic-novel inked crevice shading for grim Darkest Dungeon silhouette clarity
    float inkCrevice = smoothstep(0.46, 0.14, dn) * (1.0 - ndl * 0.55) * (1.0 - ndv * 0.35);
    vec3 specTint = mix(vec3(0.68, 0.66, 0.62), vec3(0.95, 0.24, 0.20), clotMask * 0.82);

    vec3 col = rusted * (hemiAmb + 1.06 * ndl) * (1.0 - inkCrevice * 0.72)
             + specTint * specSharp * (0.44 + clotMask * 0.44)
             + vec3(0.28, 0.20, 0.18) * specBroad * 0.10
             + mix(vec3(0.32, 0.22, 0.28), vec3(0.46, 0.56, 0.68), upFactor) * rim * 0.34
             + uRimColor * rim * 0.44;

    // Faint pulsing sickly vein/sores
    float sorePulse = 0.5 + 0.5 * sin(uTime * 3.8 + uPulsePhase + dn * 6.5);
    col += vec3(0.26, 0.025, 0.020) * clotMask * sorePulse * 0.45;

    // Real-time muzzle flash & blast light across wet flesh & rusted iron
    for (int i = 0; i < 3; i++) {
        if (uDynLightCol[i].w > 0.005) {
            vec3 ld = uDynLightPos[i].xyz - vWorldPos;
            float d2 = dot(ld, ld);
            float rad = max(1.0, uDynLightPos[i].w);
            float att = clamp(1.0 - d2 / (rad * rad), 0.0, 1.0);
            att = att * att / (1.0 + d2 * 0.14);
            if (att > 0.001) {
                vec3 L2 = ld * inversesqrt(max(d2, 0.0001));
                float ndl2 = max(dot(N, L2), 0.0);
                vec3 H2 = normalize(L2 + V);
                float spec2 = pow(max(dot(N, H2), 0.0001), 44.0);
                vec3 lCol = uDynLightCol[i].rgb * att;
                col += rusted * lCol * ndl2 * 1.12 + lCol * spec2 * 0.42;
            }
        }
    }

    // Restrained dead-slit eyes (tight horizontal slit instead of bright orb, flaring on telegraph)
    float eyeY = 1.0 - smoothstep(0.0, 0.115, abs(vLocalPos.y - 0.58));
    float eyeFwd = smoothstep(0.28, 0.68, vLocalPos.z + 0.18);
    float coreSpot = eyeY * eyeFwd;
    float innerCore = coreSpot * smoothstep(0.06, 0.24, abs(vLocalPos.x));
    float tg = clamp(uTelegraph, 0.0, 1.0);
    float tgRamp = tg * tg;
    col += uRimColor * coreSpot * (0.22 + 0.78 * tg);
    col += vec3(1.65, 0.30, 0.12) * innerCore * (0.26 + tgRamp * 1.32);

    // Deep blood-red wounds opening as HP drops
    float dmg = 1.0 - clamp(uHpRatio, 0.0, 1.0);
    float woundMask = 1.0 - smoothstep(0.60 - dmg * 0.30, 0.65 - dmg * 0.30, abs(dn - 0.5) * 2.0);
    col = mix(col, vec3(0.20, 0.012, 0.015), woundMask * dmg * 0.88);
    col += vec3(0.75, 0.07, 0.05) * woundMask * dmg * (0.30 + 0.18 * sin(uTime * 5.0));

    // Deliberate attack telegraph warning edge
    vec3 tgTint = mix(vec3(1.55, 0.52, 0.12), vec3(2.15, 0.12, 0.12), tg);
    col += tgTint * tg * (0.24 + 0.72 * rim + 0.48 * coreSpot);

    // Restrained status sigil edges
    if ((uStatusFlags & 2) != 0) col = mix(col, vec3(0.28, 0.72, 0.95), 0.36 * rim + 0.06);
    if ((uStatusFlags & 4) != 0) col += vec3(1.25, 0.82, 0.16) * (rim * 0.68 + coreSpot * 0.20);
    if ((uStatusFlags & 8) != 0) col += vec3(1.08, 0.38, 1.25) * rim * (0.64 + 0.24 * sin(uTime * 16.0));

    col += vec3(1.45, 0.95, 0.72) * uHitFlash * 0.72;

    if (uDissolve > 0.001) {
        float edge = 1.0 - smoothstep(uDissolve, uDissolve + 0.14, dn);
        col = mix(col, vec3(0.08, 0.05, 0.045), clamp(uDissolve * 0.85, 0.0, 0.85));
        col += vec3(0.58, 0.10, 0.04) * edge * 0.78;
    }

    float fog = 1.0 - exp(-pow(max(dist * 0.020, 0.0001), 1.6));
    col = mix(col, uFogColor, clamp(fog, 0.0, 0.84));

    fragColor = vec4(col, 1.0);
}
"""

    const val WEAPON_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;

out vec3 vWorldPos;
out vec3 vLocalPos;
out vec3 vNormal;
out vec2 vUv;

void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vLocalPos = aPos;
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    gl_Position = uViewProj * wp;
}
"""

    const val WEAPON_FS = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vLocalPos;
in vec3 vNormal;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uAlbedo;
uniform vec3 uCamPos;
uniform vec3 uFlashColor;
uniform float uFlashStrength;
uniform float uBloodEmber;
uniform float uUltCharge;
uniform float uAltCharge;
uniform float uRecoil;
uniform float uOverdrive;
uniform float uTime;
uniform vec3 uClassColor;
uniform vec3 uSkinTint;
uniform vec3 uSkinGlow;
uniform float uSkinMetal;
uniform float uSkinGlowScale;
uniform int uMatMode;

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(vec3(0.42, 0.88, 0.46));
    vec3 Lfill = normalize(vec3(-0.65, 0.25, 0.72));
    vec3 H = normalize(L + V);
    float ndl = max(dot(N, L), 0.0);
    float ndlFill = max(dot(N, Lfill), 0.0);
    float ndv = clamp(dot(N, V), 0.04, 0.9999);
    float rim = pow(max(1.0 - ndv, 0.0001), 2.35);

    vec4 texSample = texture(uAlbedo, vUv * 2.8);
    vec3 texLin = pow(max(texSample.rgb, vec3(0.0001)), vec3(2.2));
    float brassMask = clamp(texSample.a, 0.0, 1.0);
    vec3 accentCol = mix(uClassColor, uSkinGlow, 0.48);

    if (uMatMode == 1) {
        // Armored dark-leather gauntlet & riveted blackened-iron finger/cuff plates
        float plateZone = clamp(
            smoothstep(-0.14, -0.02, vLocalPos.y) * 0.65 +
            smoothstep(0.18, 0.30, vLocalPos.z) * 0.45 +
            smoothstep(0.55, 0.82, brassMask) * 0.35,
            0.0, 1.0
        );
        vec3 darkLeather = texLin * vec3(0.11, 0.075, 0.062) + vec3(0.014, 0.009, 0.008);
        vec3 ironPlate = texLin * vec3(0.095, 0.095, 0.11) + vec3(0.012, 0.012, 0.016);
        vec3 matCol = mix(darkLeather, ironPlate, plateZone);
        float specPlate = pow(max(dot(N, H), 0.0001), mix(24.0, 64.0, plateZone));
        float specLeather = pow(max(dot(N, H), 0.0001), 14.0);
        vec3 col = matCol * (0.22 + ndl * 1.12 + ndlFill * 0.34)
                 + vec3(0.76, 0.72, 0.70) * specPlate * (0.14 + plateZone * 0.52)
                 + vec3(0.28, 0.22, 0.20) * specLeather * 0.10
                 + vec3(0.26, 0.22, 0.24) * rim * 0.22;
        float flashClamp = min(uFlashStrength, 0.85);
        col += uFlashColor * flashClamp * (0.06 + rim * 0.36);
        fragColor = vec4(col, 1.0);
        return;
    }

    // Soot-blackened forged iron, carved runic engravings & aged brass edge wear
    float gripMask = smoothstep(-0.18, 0.06, vLocalPos.z);
    vec3 darkIron = texLin * vec3(0.068, 0.066, 0.078) * uSkinTint + vec3(0.008, 0.008, 0.011);
    vec3 wornRust = mix(darkIron, vec3(0.11, 0.036, 0.020) * uSkinTint, 0.24 * (1.0 - gripMask));
    vec3 boneGrip = texLin * vec3(0.24, 0.19, 0.15) * mix(vec3(1.0), uSkinTint, 0.55) + vec3(0.020, 0.015, 0.012);
    vec3 oldBrass = texLin * vec3(0.46, 0.29, 0.13) * mix(vec3(1.0), uSkinTint, 0.42) + vec3(0.028, 0.016, 0.007);
    vec3 matBase = mix(wornRust, boneGrip, gripMask * 0.58);
    vec3 steel = mix(matBase, oldBrass, smoothstep(0.52, 0.84, brassMask) * 0.52);

    // Sharp carved gothic runic inscription channels etched along thick iron flanks & upper spine
    float rz = fract(vLocalPos.z * 21.0);
    float ry = fract((vLocalPos.y + 0.15) * 18.0);
    float cell = floor(vLocalPos.z * 21.0);
    float runeDiag = 1.0 - smoothstep(0.048, 0.125, abs(rz - ry));
    float runeCross = (1.0 - smoothstep(0.045, 0.115, abs(rz - 0.5))) * step(0.20, abs(sin(cell * 2.13)));
    float runeBar = (1.0 - smoothstep(0.045, 0.115, abs(ry - 0.5))) * step(0.32, abs(cos(cell * 1.47)));
    float runeSpine = (1.0 - smoothstep(0.040, 0.105, abs(rz - 0.22))) * step(0.28, abs(sin(cell * 3.71)));
    float glyphPattern = clamp(max(max(runeDiag, runeCross), max(runeBar, runeSpine)), 0.0, 1.0);
    float railMask = smoothstep(0.064, 0.128, abs(vLocalPos.x)) * smoothstep(0.26, -0.58, vLocalPos.z);
    float spineMask = smoothstep(0.072, 0.140, vLocalPos.y) * smoothstep(0.18, -0.68, vLocalPos.z);
    float carvedZone = clamp(railMask + spineMask * 0.90, 0.0, 1.0);
    float carvedMask = glyphPattern * carvedZone;
    steel = mix(steel, vec3(0.008, 0.006, 0.009), carvedMask * 0.92);

    float metalF = clamp(0.76 + uSkinMetal, 0.25, 1.28);
    float specSharp = pow(max(dot(N, H), 0.0001), mix(52.0, 102.0, clamp(metalF, 0.0, 1.0)));
    float specBroad = pow(max(dot(N, H), 0.0001), 18.0);
    vec3 col = steel * (0.20 + ndl * 1.16 + ndlFill * 0.38)
             + mix(vec3(0.82, 0.84, 0.88), vec3(1.06, 0.72, 0.34), brassMask) * specSharp * (0.80 * metalF) * (1.0 - carvedMask * 0.80)
             + vec3(0.32, 0.36, 0.42) * specBroad * 0.12
             + mix(vec3(0.28, 0.34, 0.42), accentCol, 0.24) * rim * 0.28;

    // Controlled muzzle bounce (kept strictly under bloom washout threshold)
    float flashClamp = min(uFlashStrength, 0.85);
    float muzzleProximity = smoothstep(-0.18, -0.88, vLocalPos.z);
    col += uFlashColor * flashClamp * (0.08 + rim * 0.45 + muzzleProximity * 0.42);

    // Blood-crimson carved runes pulsing rhythmically with kill streak & shot recoil
    float odScale = clamp((uOverdrive - 1.0) / 3.0, 0.0, 1.0);
    float barrelMask = smoothstep(-0.22, -0.78, vLocalPos.z);
    float conduitWave = 0.5 + 0.5 * sin(vLocalPos.z * 20.0 - uTime * (4.2 + odScale * 4.5));
    float bloodBeat = 0.5 + 0.5 * sin(uTime * (4.0 + uBloodEmber * 7.5) - vLocalPos.z * 6.0);
    float streakPulse = uBloodEmber * (0.65 + 0.55 * bloodBeat);
    float altReady = uAltCharge >= 0.99 ? (0.58 + 0.22 * sin(uTime * 5.8)) : uAltCharge * 0.20;
    float runeReady = uUltCharge >= 0.99 ? (0.95 + 0.28 * sin(uTime * 7.2)) : uUltCharge * 0.32;
    float runeEmber = (0.28 + uRecoil * 1.25 + streakPulse * 1.15 + runeReady * 0.72 + altReady * 0.55) * uSkinGlowScale;
    vec3 crimsonRune = mix(vec3(1.18, 0.09, 0.07), vec3(1.92, 0.34, 0.11), clamp(uRecoil * 0.65 + uBloodEmber * 0.55, 0.0, 1.0));
    vec3 runeColor = mix(crimsonRune, accentCol, 0.18);
    col += runeColor * carvedMask * runeEmber * (0.72 + 0.28 * conduitWave);

    float heatGlow = (0.10 + uBloodEmber * 0.55 + uRecoil * 0.44 + odScale * 0.28) * uSkinGlowScale;
    col += mix(vec3(1.15, 0.24, 0.08), uSkinGlow, 0.34) * rim * heatGlow * barrelMask;
    col += mix(crimsonRune, accentCol, 0.35) * conduitWave * barrelMask * (0.08 + odScale * 0.26 + uRecoil * 0.20) * uSkinGlowScale;

    fragColor = vec4(col, 1.0);
}
"""

    const val EMISSIVE_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
uniform mat4 uModel;
uniform mat4 uViewProj;
out vec3 vWorldPos;
out vec3 vNormal;
void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(uModel) * aNormal);
    gl_Position = uViewProj * wp;
}
"""

    const val EMISSIVE_FS = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
out vec4 fragColor;
uniform vec3 uCamPos;
uniform vec4 uColor;
void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    float ndv = clamp(dot(N, V), 0.04, 0.9999);
    float core = pow(ndv, 1.75);
    float rim = pow(max(1.0 - ndv, 0.0001), 2.1);
    vec3 innerCol = uColor.rgb * (0.68 + core * 0.78) + vec3(0.26, 0.22, 0.18) * core * core;
    vec3 rimCol = uColor.rgb * rim * 0.85;
    fragColor = vec4(innerCol + rimCol, uColor.a);
}
"""

    const val SHAFT_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
uniform mat4 uModel;
uniform mat4 uViewProj;
out vec3 vNormal;
out vec2 vUv;
out vec3 vWorldPos;
void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    gl_Position = uViewProj * wp;
}
"""

    const val SHAFT_FS = """#version 300 es
precision highp float;
in vec3 vNormal;
in vec2 vUv;
in vec3 vWorldPos;
out vec4 fragColor;
uniform vec3 uCamPos;
uniform vec3 uColor;
uniform float uAlpha;
void main() {
    vec3 V = normalize(uCamPos - vWorldPos);
    float edge = pow(max(abs(dot(normalize(vNormal), V)), 0.0001), 2.2);
    float fadeY = smoothstep(0.0, 0.25, vUv.y) * smoothstep(1.0, 0.12, vUv.y);
    fragColor = vec4(uColor * edge * fadeY * uAlpha, 1.0);
}
"""

    const val QUAD_VS = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 2) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos.xy, 0.0, 1.0);
}
"""

    // Dual-Kawase Downsample with 9-tap Karis-weighted soft HDR prefilter on pass 0
    const val BLOOM_DOWNSAMPLE_FS = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uTex;
uniform vec2 uTexelSize;
uniform float uIsFirstPass;
uniform float uThreshold;
uniform float uKnee;
uniform float uFireBoost;

vec3 safeHdr(vec3 c) {
    c = mix(c, vec3(0.0), bvec3(isnan(c.r) || isinf(c.r), isnan(c.g) || isinf(c.g), isnan(c.b) || isinf(c.b)));
    return clamp(c, vec3(0.0), vec3(28.0));
}

vec3 prefilter(vec3 c) {
    float br = max(c.r, max(c.g, c.b));
    // Elevated threshold keeps stone, bone, iron, and armor crisp without white flare discs
    float thr = max(1.18, uThreshold - uFireBoost * 0.12);
    float knee = max(0.08, thr * uKnee);
    float soft = clamp(br - thr + knee, 0.0, 2.0 * knee);
    soft = (soft * soft) / max(0.0001, 4.0 * knee);
    float contrib = max(soft, br - thr) / max(br, 0.0001);
    return c * clamp(contrib, 0.0, 1.0) * (1.0 + uFireBoost * 0.14);
}

float karisWeight(vec3 c) {
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    return 1.0 / (1.0 + l * 0.28);
}

void main() {
    vec2 h = uTexelSize;
    vec3 c  = safeHdr(texture(uTex, vUv).rgb);
    vec3 tl = safeHdr(texture(uTex, vUv + vec2(-h.x,  h.y)).rgb);
    vec3 tr = safeHdr(texture(uTex, vUv + vec2( h.x,  h.y)).rgb);
    vec3 bl = safeHdr(texture(uTex, vUv + vec2(-h.x, -h.y)).rgb);
    vec3 br = safeHdr(texture(uTex, vUv + vec2( h.x, -h.y)).rgb);

    if (uIsFirstPass > 0.5) {
        // 9-tap Karis-averaged Dual-Kawase prefilter to suppress fireflies on intense cosmic flashes
        vec3 n = safeHdr(texture(uTex, vUv + vec2( 0.0,  h.y * 1.5)).rgb);
        vec3 s = safeHdr(texture(uTex, vUv + vec2( 0.0, -h.y * 1.5)).rgb);
        vec3 e = safeHdr(texture(uTex, vUv + vec2( h.x * 1.5, 0.0)).rgb);
        vec3 w = safeHdr(texture(uTex, vUv + vec2(-h.x * 1.5, 0.0)).rgb);

        c  = prefilter(c);
        tl = prefilter(tl); tr = prefilter(tr); bl = prefilter(bl); br = prefilter(br);
        n  = prefilter(n);  s  = prefilter(s);  e  = prefilter(e);  w  = prefilter(w);

        float wc  = karisWeight(c) * 4.0;
        float wd  = (karisWeight(tl) + karisWeight(tr) + karisWeight(bl) + karisWeight(br)) * 0.25;
        vec3 diag = (tl * karisWeight(tl) + tr * karisWeight(tr) + bl * karisWeight(bl) + br * karisWeight(br)) / max(0.0001, wd * 4.0);
        float wo  = (karisWeight(n) + karisWeight(s) + karisWeight(e) + karisWeight(w)) * 0.25;
        vec3 orth = (n * karisWeight(n) + s * karisWeight(s) + e * karisWeight(e) + w * karisWeight(w)) / max(0.0001, wo * 4.0);

        vec3 res = (c * wc + diag * 2.5 + orth * 1.5) / max(0.0001, wc + 4.0);
        fragColor = vec4(safeHdr(res), 1.0);
    } else {
        // Pure Dual-Kawase 5-tap downsample across pyramid mips
        vec3 res = (c * 4.0 + tl + tr + bl + br) * 0.125;
        fragColor = vec4(safeHdr(res), 1.0);
    }
}
"""

    // Dual-Kawase 8-tap Tent Upsample with Anamorphic Cosmic Flare & Spectral Mip Drift
    const val BLOOM_UPSAMPLE_FS = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uLowTex;
uniform sampler2D uHighTex;
uniform vec2 uHalfPixel;
uniform float uScatter;
uniform float uHighWeight;
uniform float uAnamorphic;
uniform float uChromaDrift;

vec3 safeHdr(vec3 c) {
    c = mix(c, vec3(0.0), bvec3(isnan(c.r) || isinf(c.r), isnan(c.g) || isinf(c.g), isnan(c.b) || isinf(c.b)));
    return clamp(c, vec3(0.0), vec3(28.0));
}

void main() {
    // Anamorphic horizontal stretch gently widens cosmic blasts into eerie cathedral lens flares
    vec2 hp = vec2(uHalfPixel.x * (1.0 + clamp(uAnamorphic, 0.0, 1.25) * 0.72), uHalfPixel.y);

    vec3 up = vec3(0.0);
    up += safeHdr(texture(uLowTex, vUv + vec2(-hp.x * 2.0, 0.0)).rgb);
    up += safeHdr(texture(uLowTex, vUv + vec2( hp.x * 2.0, 0.0)).rgb);
    up += safeHdr(texture(uLowTex, vUv + vec2(0.0, -hp.y * 2.0)).rgb);
    up += safeHdr(texture(uLowTex, vUv + vec2(0.0,  hp.y * 2.0)).rgb);
    up += safeHdr(texture(uLowTex, vUv + vec2(-hp.x, -hp.y)).rgb) * 2.0;
    up += safeHdr(texture(uLowTex, vUv + vec2( hp.x, -hp.y)).rgb) * 2.0;
    up += safeHdr(texture(uLowTex, vUv + vec2(-hp.x,  hp.y)).rgb) * 2.0;
    up += safeHdr(texture(uLowTex, vUv + vec2( hp.x,  hp.y)).rgb) * 2.0;
    up *= (1.0 / 12.0);

    // Subtle cosmic-horror spectral halo split inside outer Kawase pyramid levels
    if (uChromaDrift > 0.001) {
        vec2 cShift = vec2(hp.x * (0.9 + uChromaDrift * 2.2), 0.0);
        float rEdge = safeHdr(texture(uLowTex, vUv + cShift).rgb).r;
        float bEdge = safeHdr(texture(uLowTex, vUv - cShift).rgb).b;
        up.r = mix(up.r, rEdge, clamp(uChromaDrift * 0.45, 0.0, 0.45));
        up.b = mix(up.b, bEdge, clamp(uChromaDrift * 0.48, 0.0, 0.48));
    }

    vec3 high = safeHdr(texture(uHighTex, vUv).rgb);
    vec3 combined = high * clamp(uHighWeight, 0.25, 0.72) + up * clamp(uScatter, 0.25, 0.98);
    fragColor = vec4(safeHdr(combined), 1.0);
}
"""

    // Dedicated Linear HDR Pass: Dual-Origin Cosmic-Horror Weapon Fire/Impact Shockwaves & 9-Tap Spectral Prism
    const val CHROMATIC_IMPACT_FS = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uScene;
uniform vec2 uTexelSize;
uniform vec2 uImpactOrigin;
uniform vec2 uMuzzleOrigin;
uniform vec3 uImpactColor;
uniform vec3 uFireColor;
uniform float uWeaponImpact;
uniform float uImpactAge;
uniform float uWeaponFire;
uniform float uFireAberration;
uniform float uTime;
uniform float uShockwave;
uniform float uAberration;
uniform float uCriticalHealth;
uniform float uDamageDistort;
uniform float uSpeedPulse;
uniform float uPerfectDash;
uniform float uChromaticEnabled;
uniform float uChromaticIntensity;
uniform float uSanityMadness;
uniform float uPhantomPulse;

float hash1(float n) {
    return fract(sin(n) * 43758.5453123);
}

vec3 safeHdr(vec3 c) {
    c = mix(c, vec3(0.0), bvec3(isnan(c.r) || isinf(c.r), isnan(c.g) || isinf(c.g), isnan(c.b) || isinf(c.b)));
    return clamp(c, vec3(0.0), vec3(32.0));
}

void main() {
    vec2 center = vUv - 0.5;
    float dist = length(center);
    vec2 dir = dist > 0.0001 ? center / dist : vec2(0.0);
    float outerMask = smoothstep(0.14, 0.78, dist);
    float crosshairGuard = smoothstep(0.055, 0.22, dist);

    // Double-beat systolic/diastolic heartbeat waveform (~1.15 Hz) during critical health
    float beatPhase = fract(uTime * 1.15);
    float b1 = max(0.0, 1.0 - abs(beatPhase - 0.14) * 9.0);
    float b2 = max(0.0, 1.0 - abs(beatPhase - 0.34) * 11.0);
    float hb = b1 * b1 + 0.65 * b2 * b2;
    float critPulse = uCriticalHealth * (0.28 + 0.72 * hb);

    // 1. Projected 3D Weapon Impact Double-Harmonic Shockwave & Reality-Tear Swirl
    float impStr = clamp(uWeaponImpact, 0.0, 1.40);
    float impProg = clamp(uImpactAge * 2.35, 0.0, 1.0);
    vec2 impDelta = vUv - uImpactOrigin;
    float impDist = length(impDelta);
    vec2 impDir = impDist > 0.0001 ? impDelta / impDist : dir;
    float impAngle = atan(impDelta.y, impDelta.x);
    float voidSerrate = 1.0 + 0.16 * sin(impAngle * 7.0 + uTime * 13.0) * smoothstep(0.25, 0.9, impStr);

    float shockRadius = mix(0.04, 0.78, impProg) * voidSerrate;
    float shockBand = exp(-pow((impDist - shockRadius) * 10.5, 2.0)) * impStr;
    float echoRadius = mix(0.02, 0.56, max(0.0, impProg - 0.10)) * (2.0 - voidSerrate * 0.98);
    float echoBand = exp(-pow((impDist - echoRadius) * 14.0, 2.0)) * impStr * 0.55;
    float totalRing = shockBand + echoBand;
    float shockRipple = (shockBand * 0.021 * sin((impDist - shockRadius) * 32.0)
                       - echoBand * 0.011 * sin((impDist - echoRadius) * 42.0))
                       * smoothstep(0.015, 0.12, impDist);

    // 2. Cosmic-Horror Weapon Fire Muzzle Blast Pulse (emanates from bottom-right barrel)
    float fireStr = clamp(uWeaponFire, 0.0, 1.50);
    vec2 muzDelta = vUv - uMuzzleOrigin;
    float muzDist = length(muzDelta);
    vec2 muzDir = muzDist > 0.0001 ? muzDelta / muzDist : dir;
    float muzBlast = exp(-muzDist * 3.1) * fireStr;
    float muzRipple = muzBlast * 0.0075 * sin(muzDist * 28.0 - uTime * 36.0) * crosshairGuard;

    // 3. Global shockwave + critical heartbeat barrel warp + subtle eldritch edge swirl
    float waveOffset = uShockwave * 0.016 * sin(dist * 26.0 - (1.0 - uShockwave) * 14.0) * (1.0 - dist);
    float barrelWarp = (critPulse * 0.030 + uDamageDistort * 0.046 + fireStr * 0.007) * dist * dist;
    float critRipple = critPulse * 0.005 * sin(dist * 18.0 - uTime * 9.0) * outerMask;

    // Edge-weighted horizontal void-tear distortion during heavy damage, detonations, or heavy gun blasts
    float sliceId = floor(vUv.y * 34.0 + uTime * 3.2);
    float sliceNoise = hash1(sliceId + floor(uTime * 24.0) * 17.3) - 0.5;
    float sliceMask = step(0.62, hash1(sliceId * 3.17 + floor(uTime * 19.0) * 9.1));
    float tearAmt = uDamageDistort * uDamageDistort * 0.030 + shockBand * 0.013 + fireStr * 0.0042;
    float tearX = sliceNoise * sliceMask * tearAmt * outerMask;

    // Edge-weighted creeping madness breathing warp & inky shadow distortion waves
    float madAmt = clamp(uSanityMadness, 0.0, 1.0);
    float phPulse = clamp(uPhantomPulse, 0.0, 1.0);
    float warpIntensity = madAmt * 0.0085 + phPulse * 0.0135;
    float shadowWarpWave = sin(dist * 24.0 - uTime * 5.4 + sin(vUv.x * 12.0) * 1.5) * warpIntensity;
    vec2 madWarp = vec2(
        sin(vUv.y * 10.5 + uTime * 2.2) * (madAmt * 0.0055 + phPulse * 0.0085) + shadowWarpWave * (vUv.x - 0.5),
        cos(vUv.x * 8.8 - uTime * 1.9) * (madAmt * 0.0042 + phPulse * 0.0068) + shadowWarpWave * (vUv.y - 0.5)
    ) * outerMask * crosshairGuard;

    vec2 uv = clamp(
        vUv + dir * (waveOffset + barrelWarp + critRipple)
            + impDir * shockRipple
            + muzDir * muzRipple
            + vec2(tearX, 0.0)
            + madWarp,
        0.001,
        0.999
    );

    // 4. Dual-Origin Spectral Chromatic Aberration (center reticle stays sharp when not firing/hit)
    float caLens = (uAberration * 0.0072 + uDamageDistort * 0.0145 + critPulse * 0.0094
                  + uSpeedPulse * 0.0030 + uPerfectDash * 0.0032 + uFireAberration * 0.0056
                  + madAmt * 0.0055 + phPulse * 0.0095)
                 * (0.28 + 1.22 * dist) * dist;
    float caImpact = impStr * (0.0045 * dist + 0.0185 * totalRing);
    float caMuzzle = uFireAberration * (0.0038 * crosshairGuard + 0.0115 * muzBlast);
    vec2 caVec = dir * caLens + impDir * caImpact + muzDir * caMuzzle + vec2(tearX * 4.5, 0.0);
    if (uChromaticEnabled < 0.5) {
        caVec = vec2(0.0);
    } else {
        caVec *= clamp(uChromaticIntensity, 0.0, 3.0);
    }
    float caMag = length(caVec);

    vec3 col;
    if (caMag > 0.0022) {
        // 9-tap cosmic spectral prism (Crimson -> Amber -> Gold -> Emerald -> Cyan -> Violet)
        vec3 s0 = safeHdr(texture(uScene, clamp(uv + caVec * 1.65, 0.001, 0.999)).rgb);
        vec3 s1 = safeHdr(texture(uScene, clamp(uv + caVec * 1.24, 0.001, 0.999)).rgb);
        vec3 s2 = safeHdr(texture(uScene, clamp(uv + caVec * 0.82, 0.001, 0.999)).rgb);
        vec3 s3 = safeHdr(texture(uScene, clamp(uv + caVec * 0.41, 0.001, 0.999)).rgb);
        vec3 s4 = safeHdr(texture(uScene, uv).rgb);
        vec3 s5 = safeHdr(texture(uScene, clamp(uv - caVec * 0.41, 0.001, 0.999)).rgb);
        vec3 s6 = safeHdr(texture(uScene, clamp(uv - caVec * 0.82, 0.001, 0.999)).rgb);
        vec3 s7 = safeHdr(texture(uScene, clamp(uv - caVec * 1.24, 0.001, 0.999)).rgb);
        vec3 s8 = safeHdr(texture(uScene, clamp(uv - caVec * 1.65, 0.001, 0.999)).rgb);

        col.r = s0.r * 0.30 + s1.r * 0.30 + s2.r * 0.22 + s3.r * 0.10 + s8.r * 0.08;
        col.g = s2.g * 0.10 + s3.g * 0.22 + s4.g * 0.36 + s5.g * 0.22 + s6.g * 0.10;
        col.b = s8.b * 0.30 + s7.b * 0.30 + s6.b * 0.22 + s5.b * 0.10 + s0.b * 0.08;
    } else if (caMag > 0.00022) {
        // 3-tap crisp RGB lens fringe for subtle rapid fire / motion
        col.r = safeHdr(texture(uScene, clamp(uv + caVec, 0.001, 0.999)).rgb).r;
        col.g = safeHdr(texture(uScene, uv).rgb).g;
        col.b = safeHdr(texture(uScene, clamp(uv - caVec, 0.001, 0.999)).rgb).b;
    } else {
        col = safeHdr(texture(uScene, uv).rgb);
    }

    // 5. Eldritch prismatic rim sheen along impact shockwaves & muzzle flash halo
    if (totalRing > 0.02) {
        float lum = dot(col, vec3(0.2126, 0.7152, 0.0722));
        vec3 eldritchTint = mix(uImpactColor, vec3(0.88, 0.18, 1.22), 0.36);
        col += eldritchTint * totalRing * (0.14 + 0.18 * clamp(lum, 0.0, 1.0));
    }
    if (muzBlast > 0.03) {
        vec3 fireTint = mix(uFireColor, vec3(1.1, 0.24, 0.85), 0.22);
        col += fireTint * muzBlast * 0.085;
    }

    // 6. Peripheral hallucination double-vision ghosting when Sanity drops low
    float ghostAmt = clamp(madAmt * 0.28 + phPulse * 0.42, 0.0, 0.65) * outerMask * crosshairGuard;
    if (ghostAmt > 0.01) {
        vec2 ghostOffset = vec2(sin(uTime * 3.1) * 0.012, cos(uTime * 2.4) * 0.008) * (0.6 + phPulse * 1.1);
        vec3 phantomGhost = safeHdr(texture(uScene, clamp(uv + ghostOffset, 0.001, 0.999)).rgb);
        col = mix(col, max(col, phantomGhost * vec3(0.95, 0.52, 1.18)), ghostAmt * 0.55);
    }

    fragColor = vec4(safeHdr(col), 1.0);
}
"""

    // Final Pass: Dual-Kawase Bloom + Anamorphic Halo Composite + FXAA + ACES Filmic Tone Mapping + Vignette + Gamma
    const val COMPOSITE_ACES_FS = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uScene;
uniform sampler2D uBloom;
uniform vec2 uTexelSize;
uniform vec2 uImpactOrigin;
uniform vec2 uMuzzleOrigin;
uniform vec3 uImpactColor;
uniform vec3 uFireColor;
uniform float uBloomStrength;
uniform float uWeaponImpact;
uniform float uWeaponFire;
uniform float uHdrEnabled;
uniform float uTime;
uniform float uCriticalHealth;
uniform float uDamageDistort;
uniform float uSpeedPulse;
uniform float uDamageFlash;
uniform float uPerfectDash;
uniform float uParryFlash;
uniform float uFxaa;
uniform float uGrayscale;
uniform float uFilmGrainEnabled;
uniform float uFilmGrainIntensity;
uniform float uMotionBlurEnabled;
uniform float uMotionBlurIntensity;
uniform vec2 uMotionVector;
uniform float uAcesExposure;
uniform float uAcesContrast;
uniform float uSanityMadness;
uniform float uPhantomPulse;
uniform float uBloodVignette;
uniform vec2 uDamageBias;

vec3 acesFilm(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float grain(vec2 uv) {
    return fract(sin(dot(uv * 1024.0, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
}

vec3 sampleSceneFxaa(vec2 uv) {
    vec3 cM = texture(uScene, uv).rgb;
    if (uFxaa < 0.5) return cM;
    vec3 cN = texture(uScene, uv + vec2(0.0, uTexelSize.y)).rgb;
    vec3 cS = texture(uScene, uv - vec2(0.0, uTexelSize.y)).rgb;
    vec3 cE = texture(uScene, uv + vec2(uTexelSize.x, 0.0)).rgb;
    vec3 cW = texture(uScene, uv - vec2(uTexelSize.x, 0.0)).rgb;
    const vec3 LUMA_W = vec3(0.299, 0.587, 0.114);
    float lM = dot(cM, LUMA_W);
    float lN = dot(cN, LUMA_W);
    float lS = dot(cS, LUMA_W);
    float lE = dot(cE, LUMA_W);
    float lW = dot(cW, LUMA_W);
    float lMax = max(lM, max(max(lN, lS), max(lE, lW)));
    float lMin = min(lM, min(min(lN, lS), min(lE, lW)));
    if (lMax - lMin < 0.085) return cM;
    return (cM * 0.50 + (cN + cS + cE + cW) * 0.125);
}

void main() {
    vec2 center = vUv - 0.5;
    float dist = length(center);
    float edgeMask = smoothstep(0.24, 0.85, dist);
    float outerMask = smoothstep(0.14, 0.78, dist);

    float beatPhase = fract(uTime * 1.15);
    float b1 = max(0.0, 1.0 - abs(beatPhase - 0.14) * 9.0);
    float b2 = max(0.0, 1.0 - abs(beatPhase - 0.34) * 11.0);
    float hb = b1 * b1 + 0.65 * b2 * b2;
    float critPulse = uCriticalHealth * (0.28 + 0.72 * hb);

    vec3 col = sampleSceneFxaa(vUv);

    // Dynamic camera and velocity motion blur
    if (uMotionBlurEnabled > 0.5) {
        vec2 mVec = clamp(uMotionVector * uMotionBlurIntensity, vec2(-0.035), vec2(0.035));
        if (length(mVec) > 0.0006) {
            vec3 mb = col * 0.40;
            mb += texture(uScene, clamp(vUv - mVec * 0.75, 0.001, 0.999)).rgb * 0.20;
            mb += texture(uScene, clamp(vUv - mVec * 0.35, 0.001, 0.999)).rgb * 0.20;
            mb += texture(uScene, clamp(vUv + mVec * 0.35, 0.001, 0.999)).rgb * 0.10;
            mb += texture(uScene, clamp(vUv + mVec * 0.75, 0.001, 0.999)).rgb * 0.10;
            col = mb;
        }
    }

    // Dual-Kawase bloom with spectral weapon-fire/impact halo shift & horizontal anamorphic streak
    float impStr = clamp(uWeaponImpact, 0.0, 1.40);
    float fireStr = clamp(uWeaponFire, 0.0, 1.50);
    if (uBloomStrength > 0.001) {
        vec2 impDelta = vUv - uImpactOrigin;
        float impDist = length(impDelta);
        vec2 impDir = impDist > 0.0001 ? impDelta / impDist : (dist > 0.0001 ? center / dist : vec2(0.0));
        vec2 muzDelta = vUv - uMuzzleOrigin;
        float muzDist = length(muzDelta);
        vec2 muzDir = muzDist > 0.0001 ? muzDelta / muzDist : impDir;

        float bloomShift = impStr * 0.0072 * (0.35 + impDist) + fireStr * 0.0038 * (0.25 + exp(-muzDist * 2.5));
        vec2 shiftVec = impDir * (bloomShift * 0.72) + muzDir * (fireStr * 0.0028);

        vec3 bloom;
        if (length(shiftVec) > 0.00035) {
            bloom.r = texture(uBloom, clamp(vUv + shiftVec, 0.001, 0.999)).r;
            bloom.g = texture(uBloom, vUv).g;
            bloom.b = texture(uBloom, clamp(vUv - shiftVec, 0.001, 0.999)).b;
        } else {
            bloom = texture(uBloom, vUv).rgb;
        }

        // Restrained horizontal cosmic anamorphic flare (no blinding white discs)
        float streakImp = impStr * exp(-abs(impDelta.y) * 22.0) * exp(-abs(impDelta.x) * 2.8);
        float streakMuz = fireStr * exp(-abs(muzDelta.y) * 26.0) * exp(-abs(muzDelta.x) * 3.5);
        bloom += uImpactColor * (impStr * 0.048 * exp(-impDist * 4.6) + streakImp * 0.10);
        bloom += uFireColor * (fireStr * 0.036 * exp(-muzDist * 5.2) + streakMuz * 0.065);

        col += bloom * uBloomStrength;
    }

    // Cold desaturated blood-horror grading: deep charcoal shadows, bone-silver highlights
    col *= clamp(uAcesExposure * 0.96, 0.4, 2.4);
    if (uHdrEnabled > 0.5) {
        col = acesFilm(col * 0.94);
    } else {
        col = clamp((col * 0.92) / (col * 0.92 + vec3(1.0)), 0.0, 1.0);
    }
    if (abs(uAcesContrast - 1.0) > 0.02) {
        col = clamp(pow(col, vec3(clamp(uAcesContrast, 0.5, 2.0))), 0.0, 1.0);
    }

    float postLuma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    vec3 shadowTint = vec3(0.89, 0.91, 1.07); // cool patina & deep violet-slate shadows
    vec3 highTint = vec3(1.05, 0.97, 0.89);   // weathered bone & warm ember highlights
    col *= mix(shadowTint, highTint, smoothstep(0.08, 0.72, postLuma));
    // Subtle rich saturation preserves oxidized copper, arterial blood & deep violet stone
    float satMult = 0.93 + uSpeedPulse * 0.09 + max(uParryFlash, uPerfectDash) * 0.14;
    col = clamp(mix(vec3(postLuma), col, satMult), 0.0, 1.0);

    // Stronger peripheral desaturation & blood/madness pulse
    float madAmt = clamp(uSanityMadness, 0.0, 1.0);
    float phPulse = clamp(uPhantomPulse, 0.0, 1.0);
    float desatAmt = clamp((uDamageDistort * 0.52 + critPulse * 0.45 + madAmt * 0.42) * edgeMask, 0.0, 0.74);
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    col = mix(col, vec3(luma), desatAmt);

    // Creeping Darkest Dungeon Iron-Crown ink tendrils + directional arterial blood vignette
    float ang = atan(center.y, center.x);
    vec2 normDir = dist > 0.0001 ? center / dist : vec2(0.0);
    float biasMag = clamp(length(uDamageBias), 0.0, 1.0);
    float dirAlign = clamp(dot(normDir, normalize(uDamageBias + vec2(0.0001))) * 0.5 + 0.5, 0.0, 1.0);
    float dirWeight = mix(1.0, 0.45 + 1.15 * dirAlign, biasMag);

    float bloodLevel = clamp(max(uBloodVignette, max(uDamageFlash * 0.92, critPulse * 0.78)), 0.0, 1.25);
    float veinWave = sin(ang * 11.0 + dist * 16.0) * 0.5 + sin(ang * 23.0 - dist * 24.0 + uTime * 0.45) * 0.35;

    // Multi-harmonic pulsating inky shadow tendrils & breathing dark void
    float inkyRhythm = sin(uTime * 3.2) * 0.5 + 0.5;
    float inkySlow = cos(uTime * 1.35) * 0.5 + 0.5;
    float shadowPulse = (madAmt * 0.52 + phPulse * 0.85) * (0.82 + 0.26 * inkyRhythm + 0.14 * inkySlow);
    float tendrilWave = sin(ang * 7.0 + uTime * 2.1) * 0.09
                      + sin(ang * 15.0 - uTime * 3.2 + dist * 14.0) * 0.06
                      + cos(ang * 23.0 + uTime * 1.6 - dist * 18.0) * 0.04;
    float tendrilReach = shadowPulse * 0.30 + tendrilWave * shadowPulse;
    float bloodReach = bloodLevel * 0.18 * dirWeight + veinWave * 0.045 * bloodLevel;
    float vig = smoothstep(
        0.88 - critPulse * 0.15 - tendrilReach - bloodReach,
        0.18 - critPulse * 0.04 - shadowPulse * 0.06,
        dist
    );
    col *= mix(0.18 - critPulse * 0.10 - madAmt * 0.18 - bloodLevel * 0.08 - phPulse * 0.20, 1.0, vig);

    float flashStrength = max(uDamageFlash, critPulse * 0.76);
    float bloodRim = clamp((bloodLevel * 0.85 * dirWeight + flashStrength * 0.55) * edgeMask * (0.72 + 0.38 * veinWave), 0.0, 1.35);
    col = mix(col, col * vec3(0.62, 0.12, 0.14) + vec3(0.46, 0.018, 0.024), clamp(bloodRim * 0.72, 0.0, 0.82));
    col += vec3(0.44, 0.022, 0.026) * flashStrength * edgeMask * dirWeight;
    col += vec3(0.22, 0.012, 0.018) * uDamageDistort * outerMask;
    // Pulsing abyssal shadow fringe and spectral bruised void rim
    col += vec3(0.24, 0.025, 0.38) * (madAmt * 0.48 + phPulse * 0.95) * edgeMask * (0.80 + 0.35 * sin(ang * 9.0 + uTime * 3.2));
    col += vec3(0.08, 0.012, 0.035) * (1.0 - vig) * shadowPulse;
    col += uFireColor * fireStr * edgeMask * 0.032;
    col += vec3(0.12, 0.05, 0.04) * uSpeedPulse * smoothstep(0.38, 0.85, dist);
    col += vec3(0.08, 0.42, 0.52) * uPerfectDash * edgeMask * 0.62;
    col += vec3(0.44, 0.10, 0.16) * uParryFlash * edgeMask * 0.58;

    // Single linear -> sRGB gamma + subtle film grain against banding
    col = pow(clamp(col, 0.0, 1.0), vec3(1.0 / 2.2));
    if (uFilmGrainEnabled > 0.5) {
        float gAmount = (0.011 + uDamageDistort * 0.018 + impStr * 0.008 + madAmt * 0.015 + phPulse * 0.018) * clamp(uFilmGrainIntensity, 0.0, 2.5);
        col = clamp(col + grain(vUv + fract(uTime * 13.7)) * gAmount, 0.0, 1.0);
    }

    if (uGrayscale > 0.5) {
        float g = dot(col, vec3(0.2126, 0.7152, 0.0722));
        col = vec3(g);
    }

    fragColor = vec4(col, 1.0);
}
"""
}
