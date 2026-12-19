#version 330
#extension GL_ARB_separate_shader_objects : require

// Own fullscreen vertex shader: works for the 4-vertex quad (26.3) and the 3-vertex triangle (26.4).
layout(location = 0) out vec2 texCoord;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
    texCoord = uv;
}
