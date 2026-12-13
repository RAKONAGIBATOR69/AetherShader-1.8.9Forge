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

    float ndotl = clamp(dot(normal, lightDir), 0.0, 1.0);
    // Offset slightly along surface normal to prevent self-shadowing acne on stairs, slabs, and slopes
    float normalBias = mix(0.06, 0.02, ndotl);
    vec3 biasedPos = localPos + normal * normalBias;

    vec4 shadowClip = uLightViewProj * vec4(biasedPos, 1.0);
    vec3 shadowNdc = shadowClip.xyz / max(shadowClip.w, 0.0001);
    vec2 shadowUv = shadowNdc.xy * 0.5 + 0.5;
    float currentDepth = shadowNdc.z * 0.5 + 0.5;

    if (shadowUv.x < 0.015 || shadowUv.x > 0.985 || shadowUv.y < 0.015 || shadowUv.y > 0.985 || currentDepth > 0.998) {
        return 1.0;
    }

    float bias = max(0.0022 * (1.0 - ndotl), 0.0009);

    float shadow = 0.0;
    if (uPcfTaps >= 4) {
        float texel = 1.45 / max(uShadowRes, 256.0);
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
            float mapDepth = texture2D(uShadowMap, clamp(shadowUv + off, 0.002, 0.998)).r;
            shadow += (currentDepth - bias > mapDepth) ? 0.0 : 1.0;
        }
        shadow *= 0.25;
    } else {
        float mapDepth = texture2D(uShadowMap, shadowUv).r;
        shadow = (currentDepth - bias > mapDepth) ? 0.0 : 1.0;
    }

    float edgeFade = smoothstep(uShadowDist * 0.72, uShadowDist * 0.98, dist);
    return mix(shadow, 1.0, edgeFade);
}

void main() {
    vec4 sceneCol = texture2D(uScene, vTexCoord);
    vec3 color = sceneCol.rgb;

    if (uHasDepth == 0) {
        if (uLightingEnabled == 1) {
            vec3 grade = mix(vec3(0.72, 0.78, 0.94), uLightColor, 0.5 + 0.5 * uDayFactor);
            color *= mix(vec3(0.92), grade, 0.28);
        }
        gl_FragColor = vec4(color, sceneCol.a);
        return;
    }

    float depth = texture2D(uDepth, vTexCoord).r;
    if (depth >= 0.9995) {
        gl_FragColor = vec4(color, sceneCol.a);
        return;
    }

    vec3 localPos = reconstructViewPos(vTexCoord, depth);
    float dist = length(localPos);

    // Edge-aware 4-neighbor depth derivative prevents halo/streak artifacts on block & leaf silhouettes
    vec2 uvL = clamp(vTexCoord - vec2(uTexelSize.x, 0.0), 0.0, 1.0);
    vec2 uvR = clamp(vTexCoord + vec2(uTexelSize.x, 0.0), 0.0, 1.0);
    vec2 uvD = clamp(vTexCoord - vec2(0.0, uTexelSize.y), 0.0, 1.0);
    vec2 uvU = clamp(vTexCoord + vec2(0.0, uTexelSize.y), 0.0, 1.0);

    float dL = texture2D(uDepth, uvL).r;
    float dR = texture2D(uDepth, uvR).r;
    float dD = texture2D(uDepth, uvD).r;
    float dU = texture2D(uDepth, uvU).r;

    vec3 ddx = (abs(dR - depth) < abs(dL - depth))
        ? (reconstructViewPos(uvR, dR) - localPos)
        : (localPos - reconstructViewPos(uvL, dL));
    vec3 ddy = (abs(dU - depth) < abs(dD - depth))
        ? (reconstructViewPos(uvU, dU) - localPos)
        : (localPos - reconstructViewPos(uvD, dD));

    vec3 crossN = cross(ddx, ddy);
    float crossLen = length(crossN);
    vec3 normal = (crossLen > 1e-5) ? (crossN / crossLen) : vec3(0.0, 1.0, 0.0);

    float ao = 1.0;
    if (uHasSsao == 1) {
        ao = texture2D(uSsao, vTexCoord).r;
    }

    if (uLightingEnabled == 1) {
        vec3 activeLightDir = normalize(uSunDir.y >= -0.05 ? uSunDir : -uSunDir);
        float ndotl = dot(normal, activeLightDir);
        float wrapDiffuse = clamp((ndotl + 0.35) / 1.35, 0.0, 1.0);

        float shadowFactor = 1.0;
        if (uHasShadows == 1 && uRainStrength < 0.85) {
            shadowFactor = sampleShadow(localPos, normal, activeLightDir);
            shadowFactor = mix(shadowFactor, 1.0, uRainStrength * 0.75);
        }

        // Balanced shadow/sun contrast: deep cool shade under trees without blowing out sunlit blocks
        float sunWeight = mix(0.26, 0.74, uDayFactor) * (1.0 - uRainStrength * 0.45);
        vec3 shadowTint = mix(vec3(0.18, 0.24, 0.38), vec3(0.42, 0.48, 0.60), uDayFactor);
        vec3 ambientTerm = shadowTint * (0.44 + uAmbientStrength * 0.56) * ao;
        vec3 directTerm = uLightColor * wrapDiffuse * shadowFactor * clamp(uSunStrength, 0.25, 1.15) * sunWeight;

        vec3 lightingMod = ambientTerm + directTerm;
        color = color * mix(vec3(0.92), lightingMod, 0.72) * mix(1.0, ao, 0.48);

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
        color *= mix(1.0, ao, 0.52);
    }

    if (uFogEnabled == 1 && uUnderwater == 0) {
        float worldY = uCameraPos.y + localPos.y;
        float distFog = 1.0 - exp(-max(dist - 12.0, 0.0) * 0.0115 * uFogDensity);
        float heightFactor = clamp(exp(-(worldY - 62.0) * 0.048), 0.0, 1.0);
        float heightFog = heightFactor * (1.0 - exp(-dist * 0.024)) * uHeightFogStrength;

        // Warm peach-gold aerial perspective scatter in look-direction toward sun
        vec3 viewRay = normalize(localPos);
        float sunForward = pow(max(dot(viewRay, normalize(uSunDir)), 0.0), 3.0);
        vec3 warmHaze = mix(uFogColor, vec3(1.0, 0.74, 0.58), clamp(uTwilightFactor * 0.65 + sunForward * 0.45, 0.0, 0.85));

        float totalFog = clamp(max(distFog, heightFog), 0.0, 0.90);
        color = mix(color, warmHaze, totalFog);
    }

    gl_FragColor = vec4(color, sceneCol.a);
}
