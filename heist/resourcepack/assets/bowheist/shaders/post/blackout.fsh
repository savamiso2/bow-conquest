#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlackoutConfig {
    float Dim;
    vec3 Tint;
};

layout(location = 0) out vec4 fragColor;

float vignette(vec2 uv, float inner, float outer) {
    vec2 d = (uv - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    return smoothstep(inner, outer, length(d));
}

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float hi = max(c.r, max(c.g, c.b)), lo = min(c.r, min(c.g, c.b));
    float vivid = smoothstep(0.42, 0.62, hi - lo) * smoothstep(0.72, 0.90, hi);
    float grey = dot(c, vec3(0.30, 0.59, 0.11));
    vec3 dark = mix(vec3(grey), c, 0.35) * Tint * Dim * (1.0 - 0.6 * vignette(texCoord, 0.25, 0.9));
    fragColor = vec4(mix(dark, c, vivid), 1.0);
}
