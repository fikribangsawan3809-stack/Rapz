package com.example.game.engine

import android.opengl.GLES30
import android.util.Log

/**
 * Compiles and manages OpenGL ES 3.0 shader programs with PBR-inspired lighting,
 * screen-space micro-bump mapping, dynamic point lights, atmospheric fog, and ACES tone mapping.
 */
object ShaderPrograms {
    private const val TAG = "VectrShaders"

    const val WORLD_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNorm;
layout(location = 2) in vec2 aUv;
layout(location = 3) in float aAo;
layout(location = 4) in vec3 aTint;

uniform mat4 uMVP;
uniform mat4 uModel;
uniform mat3 uNormalMat;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out float vAo;
out vec3 vTint;

void main() {
    vec4 worldPos = uModel * vec4(aPos, 1.0);
    vWorldPos = worldPos.xyz;
    vNormal = normalize(uNormalMat * aNorm);
    vUv = aUv;
    vAo = aAo;
    vTint = aTint;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

    const val WORLD_FRAG = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in float vAo;
in vec3 vTint;

uniform sampler2D uTex;
uniform vec3 uCameraPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyColor;
uniform vec3 uGroundColor;
uniform vec3 uFogColor;
uniform float uFogDensity;

uniform vec3 uTintMul;
uniform float uRoughness;
uniform float uMetallic;
uniform float uBumpStrength;
uniform float uWetness;
uniform vec3 uEmissive;
uniform float uUnlit;
uniform float uAlpha;

uniform vec3 uFlashPos;
uniform vec3 uFlashColor;
uniform float uFlashIntensity;

uniform vec3 uPointPos0;
uniform vec3 uPointColor0;
uniform vec3 uPointPos1;
uniform vec3 uPointColor1;

uniform float uIsWeapon;

out vec4 fragColor;

vec3 acesToneMap(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

vec3 calcPointLight(vec3 pPos, vec3 pColor, vec3 N, vec3 V, vec3 albedo, float roughness, float metallic) {
    vec3 Lvec = pPos - vWorldPos;
    float distSq = max(dot(Lvec, Lvec), 0.4);
    float atten = 1.0 / (1.0 + distSq * 0.045);
    vec3 L = normalize(Lvec);
    float diff = max(dot(N, L), 0.0);
    vec3 H = normalize(L + V);
    float shininess = mix(96.0, 10.0, roughness * roughness);
    float spec = pow(max(dot(N, H), 0.0), shininess) * mix(0.25, 0.9, metallic);
    return pColor * atten * (albedo * diff + spec * 0.65);
}

void main() {
    vec4 texSample = texture(uTex, vUv);
    vec3 albedo = texSample.rgb * vTint * uTintMul;

    if (uUnlit > 0.5) {
        vec3 col = albedo + uEmissive;
        fragColor = vec4(col, texSample.a * uAlpha);
        return;
    }

    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);

    if (uBumpStrength > 0.001) {
        float lum = dot(texSample.rgb, vec3(0.299, 0.587, 0.114));
        float dx = dFdx(lum);
        float dy = dFdy(lum);
        vec3 dpx = dFdx(vWorldPos);
        vec3 dpy = dFdy(vWorldPos);
        vec3 r1 = cross(dpy, N);
        vec3 r2 = cross(N, dpx);
        float det = dot(dpx, r1);
        if (abs(det) > 1e-6) {
            vec3 surfGrad = sign(det) * (dx * r1 + dy * r2);
            N = normalize(abs(det) * N - surfGrad * uBumpStrength * 0.42);
        }
    }

    float rough = uRoughness;
    if (uWetness > 0.01 && N.y > 0.7) {
        float p1 = sin(vWorldPos.x * 0.42 + cos(vWorldPos.z * 0.37) * 1.4);
        float p2 = cos(vWorldPos.z * 0.55 - sin(vWorldPos.x * 0.28) * 1.1);
        float puddle = smoothstep(0.15, 0.75, (p1 * p2) * 0.5 + 0.5);
        rough = mix(rough, 0.07, puddle * uWetness);
        albedo = mix(albedo, albedo * 0.78, puddle * uWetness);
    }

    vec3 L = normalize(uSunDir);
    vec3 H = normalize(L + V);

    float ndl = max(dot(N, L), 0.0);
    float wrap = max((dot(N, L) + 0.22) / 1.22, 0.0);
    float sunFactor = mix(wrap, ndl, 0.55);

    float specExp = mix(128.0, 8.0, rough * rough);
    float specNorm = (specExp + 8.0) / 25.13;
    float specTerm = pow(max(dot(N, H), 0.0), specExp) * specNorm * 0.06;
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 4.0);
    vec3 F0 = mix(vec3(0.045), albedo, uMetallic);
    vec3 F = F0 + (1.0 - F0) * fresnel;

    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * vAo;

    vec3 R = reflect(-V, N);
    vec3 skyRefl = mix(uGroundColor * 0.8, uSkyColor * 1.35, clamp(R.y * 0.5 + 0.5, 0.0, 1.0));
    float reflStrength = (1.0 - rough) * (0.28 + uMetallic * 0.48 + uWetness * 0.35 * max(N.y, 0.0));
    vec3 envSpec = skyRefl * F * reflStrength * vAo;

    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.2) * (0.22 + 0.28 * uMetallic);
    vec3 rimLight = uSkyColor * rim * mix(0.65, 1.25, hemi);

    vec3 diffColor = albedo * (1.0 - uMetallic * 0.65);
    vec3 color = diffColor * (ambient * 0.92 + uSunColor * sunFactor * 1.05);
    color += (F * specTerm * uSunColor * ndl * 3.8) + envSpec + rimLight;

    vec3 Lfill = normalize(vec3(-uSunDir.x, 0.45, -uSunDir.z));
    float fillDiff = max(dot(N, Lfill), 0.0);
    color += diffColor * uSkyColor * fillDiff * 0.26 * vAo;

    color += calcPointLight(uPointPos0, uPointColor0, N, V, diffColor, rough, uMetallic);
    color += calcPointLight(uPointPos1, uPointColor1, N, V, diffColor, rough, uMetallic);

    if (uFlashIntensity > 0.005) {
        vec3 flVec = uFlashPos - vWorldPos;
        float flDist = max(dot(flVec, flVec), 0.25);
        float flAtten = uFlashIntensity / (1.0 + flDist * 0.12);
        vec3 flDir = normalize(flVec);
        float flDiff = max(dot(N, flDir), 0.18);
        color += uFlashColor * flAtten * (diffColor * flDiff + 0.18);
    }

    color += uEmissive;

    if (uIsWeapon < 0.5) {
        float dist = length(uCameraPos - vWorldPos);
        float fogAmt = 1.0 - exp(-pow(dist * uFogDensity, 1.45));
        color = mix(color, uFogColor, clamp(fogAmt, 0.0, 0.92));
    }

    color = acesToneMap(color * 1.12);
    color = pow(color, vec3(1.0 / 1.18));

    fragColor = vec4(color, texSample.a * uAlpha);
}
"""

    const val SKY_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
uniform mat4 uVP;
out vec3 vDir;

void main() {
    vDir = aPos;
    vec4 pos = uVP * vec4(aPos, 1.0);
    gl_Position = pos.xyww;
}
"""

    const val SKY_FRAG = """#version 300 es
precision highp float;

in vec3 vDir;
uniform vec3 uZenithColor;
uniform vec3 uHorizonColor;
uniform vec3 uGroundColor;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform float uTime;
uniform float uCloudStrength;

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i + vec2(0.0, 0.0)), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p *= 2.04;
        a *= 0.5;
    }
    return v;
}

void main() {
    vec3 dir = normalize(vDir);
    float h = dir.y;

    vec3 sky;
    if (h >= 0.0) {
        float t = pow(clamp(h, 0.0, 1.0), 0.55);
        sky = mix(uHorizonColor, uZenithColor, t);
    } else {
        float t = clamp(-h * 4.0, 0.0, 1.0);
        sky = mix(uHorizonColor, uGroundColor, t);
    }

    if (h > 0.02 && uCloudStrength > 0.01) {
        vec2 uv = dir.xz / (h + 0.18) * 1.15 + vec2(uTime * 0.014, uTime * 0.008);
        float c = fbm(uv);
        float cloud = smoothstep(0.45, 0.78, c) * smoothstep(0.02, 0.24, h);
        vec3 cloudCol = mix(uHorizonColor * 1.1, uSunColor * 1.08 + vec3(0.18), smoothstep(0.45, 0.9, c));
        sky = mix(sky, cloudCol, cloud * uCloudStrength);
    }

    float sunDot = max(dot(dir, normalize(uSunDir)), 0.0);
    float halo = pow(sunDot, 12.0) * 0.36 + pow(sunDot, 80.0) * 0.45;
    float disc = smoothstep(0.9965, 0.9988, sunDot) * 1.8;
    sky += uSunColor * (halo + disc);

    fragColor = vec4(sky, 1.0);
}
"""

    const val FX_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec4 aColor;

uniform mat4 uVP;
out vec4 vColor;

void main() {
    vColor = aColor;
    gl_Position = uVP * vec4(aPos, 1.0);
}
"""

    const val FX_FRAG = """#version 300 es
precision highp float;

in vec4 vColor;
out vec4 fragColor;

void main() {
    fragColor = vColor;
}
"""

    fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vShader = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vShader)
        GLES30.glAttachShader(program, fShader)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Program link failed: ${GLES30.glGetProgramInfoLog(program)}")
            GLES30.glDeleteProgram(program)
            return 0
        }
        GLES30.glDeleteShader(vShader)
        GLES30.glDeleteShader(fShader)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile failed ($type): ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}

class WorldShader(val program: Int) {
    val uMVP = GLES30.glGetUniformLocation(program, "uMVP")
    val uModel = GLES30.glGetUniformLocation(program, "uModel")
    val uNormalMat = GLES30.glGetUniformLocation(program, "uNormalMat")
    val uTex = GLES30.glGetUniformLocation(program, "uTex")
    val uCameraPos = GLES30.glGetUniformLocation(program, "uCameraPos")
    val uSunDir = GLES30.glGetUniformLocation(program, "uSunDir")
    val uSunColor = GLES30.glGetUniformLocation(program, "uSunColor")
    val uSkyColor = GLES30.glGetUniformLocation(program, "uSkyColor")
    val uGroundColor = GLES30.glGetUniformLocation(program, "uGroundColor")
    val uFogColor = GLES30.glGetUniformLocation(program, "uFogColor")
    val uFogDensity = GLES30.glGetUniformLocation(program, "uFogDensity")
    val uTintMul = GLES30.glGetUniformLocation(program, "uTintMul")
    val uRoughness = GLES30.glGetUniformLocation(program, "uRoughness")
    val uMetallic = GLES30.glGetUniformLocation(program, "uMetallic")
    val uBumpStrength = GLES30.glGetUniformLocation(program, "uBumpStrength")
    val uWetness = GLES30.glGetUniformLocation(program, "uWetness")
    val uEmissive = GLES30.glGetUniformLocation(program, "uEmissive")
    val uUnlit = GLES30.glGetUniformLocation(program, "uUnlit")
    val uAlpha = GLES30.glGetUniformLocation(program, "uAlpha")
    val uFlashPos = GLES30.glGetUniformLocation(program, "uFlashPos")
    val uFlashColor = GLES30.glGetUniformLocation(program, "uFlashColor")
    val uFlashIntensity = GLES30.glGetUniformLocation(program, "uFlashIntensity")
    val uPointPos0 = GLES30.glGetUniformLocation(program, "uPointPos0")
    val uPointColor0 = GLES30.glGetUniformLocation(program, "uPointColor0")
    val uPointPos1 = GLES30.glGetUniformLocation(program, "uPointPos1")
    val uPointColor1 = GLES30.glGetUniformLocation(program, "uPointColor1")
    val uIsWeapon = GLES30.glGetUniformLocation(program, "uIsWeapon")
}

class SkyShader(val program: Int) {
    val uVP = GLES30.glGetUniformLocation(program, "uVP")
    val uZenithColor = GLES30.glGetUniformLocation(program, "uZenithColor")
    val uHorizonColor = GLES30.glGetUniformLocation(program, "uHorizonColor")
    val uGroundColor = GLES30.glGetUniformLocation(program, "uGroundColor")
    val uSunDir = GLES30.glGetUniformLocation(program, "uSunDir")
    val uSunColor = GLES30.glGetUniformLocation(program, "uSunColor")
    val uTime = GLES30.glGetUniformLocation(program, "uTime")
    val uCloudStrength = GLES30.glGetUniformLocation(program, "uCloudStrength")
}

class FxShader(val program: Int) {
    val uVP = GLES30.glGetUniformLocation(program, "uVP")
}
