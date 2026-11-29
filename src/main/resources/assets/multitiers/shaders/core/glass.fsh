#version 330

#ifndef DESIGN_W
#define DESIGN_W 880.0
#endif

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    vec3 CameraOffset;
    vec2 ScreenSize;
    float GlintAlpha;
    float GameTime;
    int MenuBlurRadius;
    int UseRgss;
};

// Sampler0 = pre-blurred copy of the game frame (screen aligned).
uniform sampler2D Sampler0;

in vec2 texCoord0;   // 0..1 across the panel quad
in vec4 vertexColor; // rg = cursor position, a = opacity

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    // Panel size in framebuffer pixels, recovered from the UV derivatives.
    vec2 sz = 1.0 / max(vec2(abs(dFdx(texCoord0.x)), abs(dFdy(texCoord0.y))), vec2(1e-6));
    float unit = sz.x / float(DESIGN_W); // framebuffer pixels per design unit
    float radius = min(18.0 * unit, min(sz.x, sz.y) * 0.5);
    float refr = 8.0 * unit;
    vec2 cursor = (vertexColor.rg * 1.5 - 0.25) * sz;
    float opacity = vertexColor.a;

    // Signed distance to the rounded rectangle (negative inside).
    vec2 p = (texCoord0 - 0.5) * sz;
    vec2 q = abs(p) - (sz * 0.5 - radius);
    vec2 m = max(q, 0.0);
    float d = length(m) + min(max(q.x, q.y), 0.0) - radius;
    float mask = clamp(0.5 - d, 0.0, 1.0);
    if (mask <= 0.0) {
        discard;
    }
    float e = -d; // distance in from the edge, px

    // Outward normal of the shape (screen space, y up).
    vec2 g;
    if (dot(m, m) > 0.0) {
        g = normalize(m) * sign(p);
    } else if (q.x > q.y) {
        g = vec2(sign(p.x), 0.0);
    } else {
        g = vec2(0.0, sign(p.y));
    }
    g.y = -g.y;

    // Lens refraction: content bends near the rim, with a little chromatic split.
    float bevel = max(12.0, radius * 1.4);
    float t = clamp(1.0 - e / bevel, 0.0, 1.0);
    vec2 bend = g * refr * t * t;
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    vec2 px = 1.0 / ScreenSize;
    vec3 col;
    col.r = texture(Sampler0, uv + bend * px * 0.85).r;
    col.g = texture(Sampler0, uv + bend * px).g;
    col.b = texture(Sampler0, uv + bend * px * 1.2).b;

    // Frosted glass tone: boost saturation, then tint toward dark.
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(vec3(lum), col, 1.35);
    vec3 tintDark = vec3(0.055, 0.065, 0.10);
    col = mix(col, tintDark, 0.38);

    // Soft sheen from the top-left plus a faint vertical falloff.
    float sheen = clamp(1.0 - (texCoord0.x * 0.6 + texCoord0.y * 0.9), 0.0, 1.0);
    col += sheen * 0.07;

    // The cursor is a soft light held just above the pane.
    vec2 toCursor = cursor - texCoord0 * sz;
    float cd = length(toCursor) / unit;
    float spot = exp(-cd * cd / (150.0 * 150.0));
    float edgeLight = exp(-cd * cd / (230.0 * 230.0));
    col += spot * 0.085;

    // Soft light on the bevel and only a faint glint on the edge, both stronger near the cursor.
    vec2 lightDir = normalize(vec2(-0.55, 0.85));
    float facing = max(dot(g, lightDir), 0.0);
    col += t * t * (facing * 0.10 + edgeLight * 0.16);
    float rim = 1.0 - smoothstep(0.4 * unit, 1.4 * unit, e);
    col += rim * (0.03 + 0.07 * facing + 0.22 * edgeLight);
    
    // Fine grain keeps the blur from banding.
    col += (hash(gl_FragCoord.xy) - 0.5) * 0.022;

    fragColor = vec4(clamp(col, 0.0, 1.0), mask * opacity);
}
