#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform DownedConfig {
    float Amount;
    float Dark;
};

layout(location = 0) out vec4 fragColor;

float vignette(vec2 uv, float inner, float outer) {
    vec2 d = (uv - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    return smoothstep(inner, outer, length(d));
}

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float g = dot(c, vec3(0.299, 0.587, 0.114));
    c = mix(c, vec3(g) * vec3(1.0, 0.92, 0.9), Amount);
    c *= 1.0 - Dark * vignette(texCoord, 0.2, 0.9);
    fragColor = vec4(c, 1.0);
}
