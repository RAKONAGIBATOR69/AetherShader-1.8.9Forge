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

    // Slope-scaled bias to mitigate shadow acne and peter-panning
    float ndotl = clamp(dot(normal, lightDir), 0.0, 1.0);
    float bias = max(0.0018 * (1.0 - ndotl), 0.0006);

    float shadow = 0.0;
    if (uPcfTaps >= 4) {
        float texel = 1.0 / max(uShadowRes, 256.0);
        vec2 offsets[4];
        offsets[0] = vec2(-texel, -texel);
        offsets[1] = vec2( texel, -texel);
        offsets[2] = vec2(-texel,  texel);
        offsets[3] = vec2( texel,  texel);
        for (int i = 0; i < 4; i++) {
            float mapDepth = texture2D(uShadowMap, shadowUv + offsets[i]).r;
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
        // Fallback path when depth blit is unavailable on legacy drivers
        if (uLightingEnabled == 1) {
            vec3 grade = mix(vec3(0.75, 0.82, 0.98), uLightColor, 0.5 + 0.5 * uDayFactor);
            color *= mix(vec3(1.0), grade, 0.22);
        }
        gl_FragColor = vec4(color, sceneCol.a);
        return;
    }

    float depth = texture2D(uDepth, vTexCoord).r;
    if (depth >= 0.9995) {
        // Sky pixel: apply subtle twilight warmth / storm mood without darkening sky
        if (uLightingEnabled == 1) {
            color = mix(color, color * mix(vec3(0.85, 0.90, 1.05), uLightColor, 0.45), 0.15);
        }
        gl_FragColor = vec4(color, sceneCol.a);
        return;
    }

    vec3 localPos = reconstructViewPos(vTexCoord, depth);
    float dist = length(localPos);

    // Reconstruct approximate surface normal from neighbor depth taps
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
        // Soft wrap diffuse keeps shaded block faces readable on low-end displays
        float wrapDiffuse = clamp((ndotl + 0.45) / 1.45, 0.0, 1.0);

        float shadowFactor = 1.0;
        if (uHasShadows == 1 && uRainStrength < 0.85) {
            shadowFactor = sampleShadow(localPos, normal, activeLightDir);
            shadowFactor = mix(shadowFactor, 1.0, uRainStrength * 0.75);
        }

        float lightWeight = mix(0.35, 1.0, uDayFactor) * (1.0 - uRainStrength * 0.45);
        vec3 ambientTerm = mix(vec3(0.16, 0.20, 0.30), vec3(0.45, 0.52, 0.64), uDayFactor) * (0.4 + uAmbientStrength * 0.8) * ao;
        vec3 directTerm = uLightColor * wrapDiffuse * shadowFactor * uSunStrength * lightWeight;

        vec3 lightingMod = ambientTerm + directTerm;
        // Blend gently with vanilla Minecraft lightmap so torches/caves stay accurately lit
        color = color * mix(vec3(1.0), lightingMod, 0.48) * mix(1.0, ao, 0.45);
    } else if (uHasSsao == 1) {
        color *= mix(1.0, ao, 0.50);
    }

    // Distance + height fog (skipped underwater so vanilla underwater tint remains accurate)
    if (uFogEnabled == 1 && uUnderwater == 0) {
        float worldY = uCameraPos.y + localPos.y;
        float distFog = 1.0 - exp(-max(dist - 18.0, 0.0) * 0.0085 * uFogDensity);
        float heightFactor = clamp(exp(-(worldY - 58.0) * 0.055), 0.0, 1.0);
        float heightFog = heightFactor * (1.0 - exp(-dist * 0.018)) * uHeightFogStrength;
        float totalFog = clamp(max(distFog, heightFog), 0.0, 0.88);
        color = mix(color, uFogColor, totalFog);
    }

    gl_FragColor = vec4(color, sceneCol.a);
}
