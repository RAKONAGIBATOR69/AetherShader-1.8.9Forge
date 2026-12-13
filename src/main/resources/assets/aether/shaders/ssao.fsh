#version 120

uniform sampler2D uDepth;
uniform vec2 uTexelSize;
uniform int uSamples;
uniform float uTime;

varying vec2 vTexCoord;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float linearizeDepth(float d) {
    float zNear = 0.05;
    float zFar = 256.0;
    float zNdc = d * 2.0 - 1.0;
    return (2.0 * zNear * zFar) / (zFar + zNear - zNdc * (zFar - zNear));
}

void main() {
    float depth = texture2D(uDepth, vTexCoord).r;
    if (depth >= 0.9995) {
        gl_FragColor = vec4(1.0);
        return;
    }

    float centerZ = linearizeDepth(depth);
    float radiusPx = clamp(24.0 / max(centerZ, 1.5), 2.0, 14.0);
    float angleBase = hash12(gl_FragCoord.xy) * 6.283185;

    int count = uSamples;
    if (count > 16) count = 16;
    if (count < 4) count = 4;

    float occ = 0.0;
    for (int i = 0; i < 16; i++) {
        if (i >= count) break;
        float fi = float(i);
        float ang = angleBase + fi * 2.3999632; // Golden angle spiral
        float rad = ((fi + 0.5) / float(count)) * radiusPx;
        vec2 offset = vec2(cos(ang), sin(ang)) * rad * uTexelSize;
        float sampleD = texture2D(uDepth, clamp(vTexCoord + offset, 0.001, 0.999)).r;
        float sampleZ = linearizeDepth(sampleD);

        float diff = centerZ - sampleZ;
        float rangeCheck = smoothstep(2.8, 0.05, abs(diff));
        if (diff > 0.035 && diff < 2.5) {
            occ += rangeCheck;
        }
    }

    float ao = 1.0 - clamp((occ / float(count)) * 0.85, 0.0, 0.65);
    gl_FragColor = vec4(ao, ao, ao, 1.0);
}
