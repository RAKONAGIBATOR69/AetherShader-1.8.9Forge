#version 120

uniform sampler2D uScene;
uniform sampler2D uDepth;
uniform sampler2D uSsao;
uniform sampler2D uShadowMap;

uniform mat4 uInvViewProj;
uniform mat4 uLightViewProj;
uniform vec2 uTexelSize;
uniform vec3 uCameraPos;
uniform vec3 uSunDir;
uniform vec3 uLightColor;
uniform vec3 uFogColor;

uniform int uHasDepth;
uniform int uHasSsao;
uniform int uHasShadows;
uniform int uPcfTaps;
uniform float uShadowRes;
uniform float uShadowDist;

uniform int uLightingEnabled;
uniform float uAmbientStrength;
uniform float uSunStrength;
uniform float uDayFactor;
uniform float uTwilightFactor;
uniform float uRainStrength;

uniform int uFogEnabled;
uniform float uFogDensity;
uniform float uHeightFogStrength;
uniform int uUnderwater;

varying vec2 vTexCoord;

vec3 reconstructViewPos(vec2 uv, float depth) {
    vec4 ndc = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 world = uInvViewProj * ndc;
    return world.xyz / max(world.w, 0.0001);
}

float bayer4x4(vec2 fragCoord) {
    vec2 p = mod(floor(fragCoord), 4.0);
    int idx = int(p.x) + int(p.y) * 4;
    if (idx == 0) return 0.0 / 16.0;
    if (idx == 1) return 8.0 / 16.0;
    if (idx == 2) return 2.0 / 16.0;
    if (idx == 3) return 10.0 / 16.0;
    if (idx == 4) return 12.0 / 16.0;
    if (idx == 5) return 4.0 / 16.0;
    if (idx == 6) return 14.0 / 16.0;
    if (idx == 7) return 6.0 / 16.0;
    if (idx == 8) return 3.0 / 16.0;
    if (idx == 9) return 11.0 / 16.0;
    if (idx == 10) return 1.0 / 16.0;
    if (idx == 11) return 9.0 / 16.0;
    if (idx == 12) return 15.0 / 16.0;
    if (idx == 13) return 7.0 / 16.0;
    if (idx == 14) return 13.0 / 16.0;
    return 5.0 / 16.0;
}

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float sampleShadow(vec3 localPos, vec3 normal, vec3 lightDir) {
    float dist = length(localPos);
    if (dist > uShadowDist) {
        return 1.0;
    }

    vec4 shadowClip = uLightViewProj * vec4(localPos, 1.0);
    vec3 shadowNdc = shadowClip.xyz / max(shadowClip.w, 0.0001);
    vec2 shadowUv = shadowNdc.xy * 0.5 + 0.5;
    float currentDepth = shadowNdc.z * 0.5 + 0.5;

    if (shadowUv.x < 0.01 || shadowUv.x > 0.99 || shadowUv.y < 0.01 || shadowUv.y > 0.99 || currentDepth > 0.999) {
        return 1.0;
    }

    float ndotl = clamp(dot(normal, lightDir), 0.0, 1.0);
    float bias = max(0.0018 * (1.0 - ndotl), 0.0006);

    float shadow = 0.0;
    if (uPcfTaps >= 4) {
        float texel = 1.2 / max(uShadowRes, 256.0);
        float angle = bayer4x4(gl_FragCoord.xy) * 6.283185;
        float cs = cos(angle);
        float sn = sin(angle);
        mat2 rot = mat2(cs, -sn, sn, cs);

        vec2 offsets[4];
        offsets[0] = vec2(-0.75, -0.75);
        offsets[1] = vec2( 0.75, -0.75);
        offsets[2] = vec2(-0.75,  0.75);
        offsets[3] = vec2( 0.75,  0.75);
        for (int i = 0; i < 4; i++) {
            vec2 off = (rot * offsets[i]) * texel;
            float mapDepth = texture2D(uShadowMap, clamp(shadowUv + off, 0.001, 0.999)).r;
            shadow += (currentDepth - bias > mapDepth) ? 0.0 : 1.0;
        }
        shadow *= 0.25;
    } else {
        float mapDepth = texture2D(uShadowMap, shadowUv).r;
        shadow = (currentDepth - bias > mapDepth) ? 0.0 : 1.0;
    }

    float edgeFade = smoothstep(uShadowDist * 0.78, uShadowDist, dist);
    return mix(shadow, 1.0, edgeFade);
}

void main() {
    vec4 sceneCol = texture2D(uScene, vTexCoord);
    vec3 color = sceneCol.rgb;

    if (uHasDepth == 0) {
        if (uLightingEnabled == 1) {
            vec3 grade = mix(vec3(0.75, 0.82, 0.98), uLightColor, 0.5 + 0.5 * uDayFactor);
            color *= mix(vec3(1.0), grade, 0.22);
        }
        gl_FragColor = vec4(color, sceneCol.a);
        return;
    }

    float depth = texture2D(uDepth, vTexCoord).r;
    if (depth >= 0.9995) {
        if (uLightingEnabled == 1) {
            color = mix(color, color * mix(vec3(0.85, 0.90, 1.05), uLightColor, 0.45), 0.15);
        }
        gl_FragColor = vec4(color, sceneCol.a);
        return;
    }

    vec3 localPos = reconstructViewPos(vTexCoord, depth);
    float dist = length(localPos);

    float dR = texture2D(uDepth, clamp(vTexCoord + vec2(uTexelSize.x, 0.0), 0.0, 1.0)).r;
    float dU = texture2D(uDepth, clamp(vTexCoord + vec2(0.0, uTexelSize.y), 0.0, 1.0)).r;
    vec3 pR = reconstructViewPos(vTexCoord + vec2(uTexelSize.x, 0.0), dR);
    vec3 pU = reconstructViewPos(vTexCoord + vec2(0.0, uTexelSize.y), dU);
    vec3 normal = normalize(cross(pR - localPos, pU - localPos));

    float ao = 1.0;
    if (uHasSsao == 1) {
        ao = texture2D(uSsao, vTexCoord).r;
    }

    if (uLightingEnabled == 1) {
        vec3 activeLightDir = normalize(uSunDir.y >= -0.05 ? uSunDir : -uSunDir);
        float ndotl = dot(normal, activeLightDir);
        float wrapDiffuse = clamp((ndotl + 0.45) / 1.45, 0.0, 1.0);

        float shadowFactor = 1.0;
        if (uHasShadows == 1 && uRainStrength < 0.85) {
            shadowFactor = sampleShadow(localPos, normal, activeLightDir);
            shadowFactor = mix(shadowFactor, 1.0, uRainStrength * 0.75);
        }

        float lightWeight = mix(0.38, 1.0, uDayFactor) * (1.0 - uRainStrength * 0.45);
        vec3 coolShadowTint = mix(vec3(0.15, 0.20, 0.34), vec3(0.42, 0.52, 0.68), uDayFactor);
        vec3 ambientTerm = coolShadowTint * (0.42 + uAmbientStrength * 0.82) * ao;
        vec3 directTerm = uLightColor * wrapDiffuse * shadowFactor * uSunStrength * lightWeight;

        vec3 lightingMod = ambientTerm + directTerm;
        color = color * mix(vec3(1.0), lightingMod, 0.50) * mix(1.0, ao, 0.42);

        // Rain-wet puddle sheen on upward-facing outdoor surfaces
        if (uRainStrength > 0.05 && uUnderwater == 0 && normal.y > 0.72) {
            vec2 worldXZ = uCameraPos.xz + localPos.xz;
            float puddle = smoothstep(0.46, 0.72, valueNoise2D(worldXZ * 0.32));
            vec3 viewDir = normalize(-localPos);
            float fresnel = pow(1.0 - clamp(dot(normal, viewDir), 0.05, 1.0), 3.0);
            float sheen = puddle * uRainStrength * fresnel * 0.42 * (1.0 - smoothstep(28.0, 72.0, dist));
            color = mix(color, mix(uFogColor, vec3(0.55, 0.64, 0.76), 0.35), sheen);
        }
    } else if (uHasSsao == 1) {
        color *= mix(1.0, ao, 0.50);
    }

    if (uFogEnabled == 1 && uUnderwater == 0) {
        float worldY = uCameraPos.y + localPos.y;
        float distFog = 1.0 - exp(-max(dist - 18.0, 0.0) * 0.0082 * uFogDensity);
        float heightFactor = clamp(exp(-(worldY - 58.0) * 0.055), 0.0, 1.0);
        float heightFog = heightFactor * (1.0 - exp(-dist * 0.018)) * uHeightFogStrength;
        float totalFog = clamp(max(distFog, heightFog), 0.0, 0.88);
        color = mix(color, uFogColor, totalFog);
    }

    gl_FragColor = vec4(color, sceneCol.a);
}
