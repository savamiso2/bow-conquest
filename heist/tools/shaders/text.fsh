#version 330
#extension GL_ARB_separate_shader_objects : require

// BowHeist: バニラ 26.3 の core/text.fsh に、HUDの部品（帯・コンパス・ゲージ）を足したもの。text.vsh を参照。

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
#endif

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in vec4 bhPart;
layout(location = 5) in vec2 bhLocal;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif

    #if !defined(IS_SEE_THROUGH) && !defined(IS_GUI)

    #ifdef OIT_ACCUMULATE
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
    #else
    vec4 fogColor = FogColor;
    #endif

    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
    #endif

    return color;
}


// ---------------------------------------------------------------- HUDの部品。p は部品の左上からのpx（0.5px刻みのドット）
const vec3 INK = vec3(0.027, 0.090, 0.106), SAND = vec3(0.945, 0.886, 0.741), GOLD = vec3(0.965, 0.753, 0.306), ALERT = vec3(1.0, 0.369, 0.286);
const vec3 RED = vec3(0.757, 0.251, 0.239), BLUE = vec3(0.231, 0.435, 0.839);

void over(inout vec4 dst, vec3 c, float a) {
    a = clamp(a, 0.0, 1.0);
    float o = a + dst.a * (1.0 - a);
    dst = vec4(o > 0.0 ? (c * a + dst.rgb * dst.a * (1.0 - a)) / o : c, o);
}

float box(vec2 p, vec2 a, vec2 b) {
    return p.x >= a.x && p.x < b.x && p.y >= a.y && p.y < b.y ? 1.0 : 0.0;
}

// 右に傾いた帯。上へ行くほど右へずれる
vec2 lean(vec2 p, float h, float k) {
    return vec2(p.x - (h - p.y) * k, p.y);
}

// 区切りのあるゲージ
vec4 segments(vec2 p, vec2 size, float n, float fill, vec3 on) {
    vec4 o = vec4(0.0);
    float k = 0.4, w = size.x - size.y * k;
    vec2 q = lean(p, size.y, k);
    if (q.x < 0.0 || q.x >= w) return o;
    float cell = w / n, i = floor(q.x / cell), x = q.x - i * cell;
    if (x > cell - 1.5) return o;
    over(o, INK, 0.72);
    float lit = clamp(fill * n - i, 0.0, 1.0) * (cell - 1.5);
    if (x < lit) over(o, p.y < 1.0 ? mix(on, vec3(1.0), 0.45) : p.y >= size.y - 1.0 ? on * 0.72 : on, 1.0);
    return o;
}

// 点数の帯。先に走っているチームは縁が金、光が流れる
vec4 plate(vec2 p, vec2 size, vec3 team, float fromRight, float state, float t) {
    vec4 o = vec4(0.0);
    float k = fromRight > 0.5 ? -0.32 : 0.32, h = 17.0;
    vec2 q = fromRight > 0.5 ? vec2(p.x - p.y * 0.32, p.y) : lean(p, h, 0.32);
    float w = size.x - h * 0.32;
    if (q.x < 0.0 || q.x >= w || p.y >= h) return o;
    bool mine = mod(state, 2.0) > 0.5, lead = state > 1.5;
    float along = fromRight > 0.5 ? 1.0 - q.x / w : q.x / w;     // 0 = 外側、1 = 時計の側
    vec3 c = mix(team * 0.52, team, smoothstep(0.0, 1.0, along));
    // 石に彫った市松の模様
    vec2 g = floor(q / 2.0);
    c *= 1.0 + 0.07 * (mod(g.x + g.y, 2.0) * 2.0 - 1.0) * (1.0 - along);
    if (lead) c += 0.30 * smoothstep(9.0, 0.0, abs(q.x - (t * 1.5 - 0.25) * w + (p.y - 8.0) * 0.6));
    over(o, c, 0.93);
    vec3 rim = lead ? GOLD : mix(team, SAND, 0.35);
    if (p.y >= h - 2.0) over(o, rim, mine ? 1.0 : 0.55);
    if (p.y < 1.0) over(o, mix(team, vec3(1.0), 0.4), 0.7);
    if (mine && (fromRight > 0.5 ? q.x >= w - 2.0 : q.x < 2.0)) over(o, SAND, 1.0);
    return o;
}

// 時計の板。下の線が残り時間、点がラウンド
vec4 clockPlate(vec2 p, vec2 size, float left, float state) {
    vec4 o = vec4(0.0);
    float round = mod(state, 4.0);
    bool hot = state > 3.5;
    float cx = abs(p.x - size.x * 0.5), cut = max(0.0, p.y - 14.0) * 0.8;
    float half_ = size.x * 0.5 - cut;
    if (p.y < 21.0 && cx < half_) {
        over(o, mix(INK, vec3(0.08, 0.22, 0.23), p.y / 21.0), 0.86);
        if (cx >= half_ - 1.0 || p.y < 1.0) over(o, GOLD, 0.55);
    }
    if (p.y >= 21.0 && p.y < 23.0 && cx < half_ + 0.5) {
        over(o, INK, 0.9);
        if (cx < (half_ - 1.0) * left) over(o, hot ? ALERT : GOLD, 1.0);
    }
    vec2 q = lean(p - vec2(size.x * 0.5 - 15.0, 25.0), 3.0, 0.4);
    float i = floor(q.x / 10.0);
    if (q.y >= 0.0 && q.y < 3.0 && i >= 0.0 && i < 3.0 && q.x - i * 10.0 < 8.0) {
        over(o, INK, 0.75);
        if (i <= round) over(o, i < round ? GOLD * 0.72 : GOLD, 1.0);
    }
    return o;
}

// 搬入口のコンパス。外の輪が、移るまでの残り時間
vec4 dial(vec2 p, vec2 size, float left, float state) {
    vec4 o = vec4(0.0);
    vec2 d = p - size * 0.5;
    float r = length(d);
    if (r > 13.0) return o;
    over(o, INK, r < 9.5 ? 0.66 : 0.9);
    float a = atan(d.x, -d.y) / 6.2831853;
    a = a < 0.0 ? a + 1.0 : a;
    if (r >= 10.0 && r < 12.3) over(o, state > 0.5 ? ALERT : GOLD, a < left ? 1.0 : 0.16);
    if (r >= 8.0 && r < 9.5 && abs(fract(a * 8.0 + 0.5) - 0.5) < 0.09 * 8.0 / r) over(o, SAND, 0.38);
    return o;
}

vec4 needle(vec2 p, vec2 size, float turn, float state) {
    vec4 o = vec4(0.0);
    vec2 d = p - size * 0.5;
    float a = turn * 6.2831853, cs = cos(a), sn = sin(a);
    vec2 q = vec2(d.x * cs + d.y * sn, -d.x * sn + d.y * cs);    // 上が 0、時計回り
    vec3 team = mod(state, 2.0) > 0.5 ? vec3(0.42, 0.65, 1.0) : vec3(1.0, 0.43, 0.35);
    float tail = q.y > 0.0 ? 2.2 * (1.0 - abs(q.x) / 5.2) : 0.0;
    float shape = max(abs(q.x) * 1.45 - (q.y + 8.0) * 0.72, q.y - 5.8 + (4.6 - abs(q.x)) * 0.62);   // 矢じり
    bool closed = state > 1.5;
    if (shape < 1.1) over(o, INK, 1.0);
    if (shape < 0.0) {
        if (closed) over(o, shape < -1.3 ? INK : SAND, 1.0);
        else over(o, q.x < 0.0 ? mix(team, vec3(1.0), 0.38) : team, 1.0);
    }
    return o;
}

// 角の下敷き。画面の端が濃く、中央へ薄くなる
vec4 shade(vec2 p, vec2 size, float right) {
    float x = right > 0.5 ? size.x - p.x : p.x;
    float a = 0.62 * (1.0 - smoothstep(0.35, 1.0, x / size.x)) * smoothstep(0.0, 8.0, p.y);
    return vec4(INK, a);
}

vec4 tile(vec2 p, vec2 size, float state) {
    vec4 o = vec4(0.0);
    float w = size.x - size.y * 0.16;
    vec2 q = lean(p, size.y, 0.16);
    if (q.x < 0.0 || q.x >= w) return o;
    bool on = mod(state, 2.0) > 0.5, none = state > 1.5;
    float edge = min(min(q.x, w - q.x), min(p.y, size.y - p.y));
    over(o, on ? vec3(0.36, 0.25, 0.07) : INK, none ? 0.45 : 0.82);
    if (on) over(o, GOLD, 0.35 * smoothstep(8.0, size.y, p.y));
    if (edge < 1.0) over(o, on ? GOLD : SAND, on ? 1.0 : 0.28);
    if (on && p.y >= size.y - 2.0) over(o, GOLD, 1.0);
    return o;
}

vec4 crew(vec2 p, float n) {
    vec4 o = vec4(0.0);
    float have = floor(n / 16.0), need = mod(n, 16.0), i = floor(p.x / 9.0);
    if (i >= max(have, need)) return o;
    vec2 q = p - vec2(i * 9.0 + 4.0, 0.0);
    float head = length(q - vec2(0.0, 2.2)), body = length((q - vec2(0.0, 9.0)) * vec2(1.0, 0.85));
    float s = min(head - 2.1, max(body - 3.8, q.y - 9.0));
    if (s < 0.9) over(o, INK, 0.85);
    if (s < 0.0) over(o, i < have ? GOLD : SAND, i < have ? 1.0 : 0.28);
    return o;
}

// 倒れている間: 赤い輪が、移るまでの残り時間。まわりの点が頭の耐久
vec4 fallen(vec2 p, vec2 size, float left, float hits) {
    vec4 o = vec4(0.0);
    vec2 d = p - size * 0.5;
    float r = length(d), a = atan(d.x, -d.y) / 6.2831853;
    a = a < 0.0 ? a + 1.0 : a;
    if (r < 15.0) over(o, INK, 0.82);
    if (r >= 15.0 && r < 17.3) over(o, a < left ? ALERT : INK, a < left ? 1.0 : 0.7);
    for (int i = 0; i < 3; i++) {
        vec2 c = vec2((float(i) - 1.0) * 6.0, 13.0);
        float k = abs(d.x - c.x) + abs(d.y - c.y);
        if (k < 3.6) over(o, INK, 1.0);
        if (k < 2.4) over(o, float(i) < hits ? SAND : ALERT * 0.45, 1.0);
    }
    return o;
}

vec4 part(int kind, vec2 uv, float v, float s) {
    vec2 size = kind <= 1 ? vec2(90.0, 18.0) : kind == 2 ? vec2(64.0, 32.0) : kind <= 4 ? vec2(28.0) : kind == 5 ? vec2(90.0, 9.0)
              : kind == 6 ? vec2(160.0, 40.0) : kind == 7 ? vec2(24.0) : kind == 8 ? vec2(42.0, 7.0) : kind == 9 ? vec2(120.0, 6.0)
              : kind == 10 ? vec2(48.0, 12.0) : kind == 11 ? vec2(36.0) : kind == 12 ? vec2(48.0, 6.0) : vec2(200.0, 20.0);
    vec2 p = (floor(uv * size * 2.0) + 0.5) * 0.5;
    if (kind == 0) return plate(p, size, RED, 0.0, s, v);
    if (kind == 1) return plate(p, size, BLUE, 1.0, s, v);
    if (kind == 2) return clockPlate(p, size, v, s);
    if (kind == 3) return dial(p, size, v, s);
    if (kind == 4) return needle(p, size, v, s);
    if (kind == 5) return segments(p, size, 10.0, v, s > 0.5 ? ALERT : SAND);
    if (kind == 6) return shade(p, size, s);
    if (kind == 7) return tile(p, size, s);
    if (kind == 8) return segments(p, size, 6.0, v, s > 0.5 ? SAND : GOLD);
    if (kind == 9) return segments(p, size, 1.0, v, mix(ALERT, GOLD, smoothstep(0.2, 0.7, v)));
    if (kind == 10) return crew(p, floor(v * 255.0 + 0.5));
    if (kind == 11) return fallen(p, size, v, s);
    if (kind == 12) return segments(p, size, 8.0, v, GOLD);
    return vec4(INK, 0.58 * (1.0 - smoothstep(0.62, 1.0, abs(p.x / size.x * 2.0 - 1.0))) * smoothstep(0.0, 3.0, min(p.y, size.y - p.y)));
}

void main() {
    #ifdef IS_GRAYSCALE
    vec4 texColor = texture(Sampler0, texCoord0).rrrr;
    #else
    vec4 texColor = texture(Sampler0, texCoord0);
    #endif

    vec4 color = texColor * vertexColor * ColorModulator;

    if (bhPart.x > 0.5) {
        color = part(int(bhPart.x - 0.5), bhLocal, bhPart.y, bhPart.z);
        color.a *= vertexColor.a * ColorModulator.a;
        if (color.a < 0.01) {
            discard;
        }
    } else if (color.a < 0.1) {
        discard;
    }

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
