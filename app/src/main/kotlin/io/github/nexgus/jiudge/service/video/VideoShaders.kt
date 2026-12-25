package io.github.nexgus.jiudge.service.video

/** 影片的著色器 (PIS §5.12.3, §5.12.4). */
internal object VideoShaders {
    /** 頂點只含高度與法向量的兩個分量, 水平位置由頂點在整個網面中的行與列得出, 使相鄰兩塊的邊緣完全重合. */
    const val TERRAIN_VERTEX = """#version 300 es
layout(location = 0) in float aHeight;
layout(location = 1) in vec2 aSlope;
uniform mat4 uCamera;
uniform vec4 uGrid;
uniform ivec2 uBlock;
uniform int uColumns;
out vec3 vPosition;
out vec3 vNormal;
void main() {
  ivec2 cell = uBlock + ivec2(gl_VertexID % uColumns, gl_VertexID / uColumns);
  vec2 ground = uGrid.xy + vec2(cell) * uGrid.zw;
  vPosition = vec3(ground.x, aHeight, ground.y);
  vNormal = vec3(aSlope.x, sqrt(max(0.0, 1.0 - dot(aSlope, aSlope))), aSlope.y);
  gl_Position = uCamera * vec4(vPosition, 1.0);
}"""

    const val DEPTH_FRAGMENT = """#version 300 es
precision mediump float;
void main() {
}"""

    /** uMeters 為經度與緯度 1 度的長度, 以及原點緯度的餘弦與正切. */
    const val TERRAIN_FRAGMENT = """#version 300 es
precision highp float;
precision highp sampler2DShadow;
in vec3 vPosition;
in vec3 vNormal;
out vec4 outColor;
uniform vec3 uSun;
uniform vec3 uEye;
uniform vec3 uSky;
uniform mat4 uLight;
uniform sampler2DShadow uShadow;
uniform float uShadowBias;
uniform sampler2D uNear;
uniform sampler2D uMiddle;
uniform sampler2D uFar;
uniform vec2 uScale[3];
uniform vec2 uOffset[3];
uniform vec4 uMeters;
uniform float uHaze;

const vec3 BEYOND = vec3(0.66, 0.79, 0.68);

// 平面座標換算為以原點為準的麥卡托座標, 單位為弧度, 向東與向南為正.
vec2 mercator(vec2 p) {
  float east = radians(p.x / uMeters.x);
  float north = radians(-p.y / uMeters.y);
  return vec2(east, -(north + 0.5 * north * north * uMeters.w) / uMeters.z);
}

// 與貼圖中心的距離, 0.5 為邊緣.
float reach(vec2 uv) {
  return max(abs(uv.x - 0.5), abs(uv.y - 0.5));
}

float light(vec3 p) {
  vec3 at = (uLight * vec4(p, 1.0)).xyz * 0.5 + 0.5;
  float inside = smoothstep(0.5, 0.44, reach(at.xy));
  if (inside <= 0.0) return 1.0;
  float sum = 0.0;
  vec2 texel = vec2(2.2) / vec2(textureSize(uShadow, 0));
  for (int y = -3; y <= 3; y++) {
    for (int x = -3; x <= 3; x++) sum += texture(uShadow, vec3(at.xy + vec2(x, y) * texel, at.z - uShadowBias));
  }
  return mix(1.0, sum / 49.0, inside);
}

void main() {
  vec3 normal = normalize(vNormal);
  vec2 at = mercator(vPosition.xz);
  vec2 nearAt = at * uScale[0] + uOffset[0];
  vec2 middleAt = at * uScale[1] + uOffset[1];
  vec2 farAt = at * uScale[2] + uOffset[2];
  vec3 nearColor = texture(uNear, nearAt).rgb;
  vec3 middleColor = texture(uMiddle, middleAt).rgb;
  vec3 farColor = texture(uFar, farAt).rgb;
  farColor = mix(farColor, BEYOND, smoothstep(0.46, 0.495, reach(farAt)));
  middleColor = mix(middleColor, farColor, smoothstep(0.45, 0.495, reach(middleAt)));
  vec3 color = mix(nearColor, middleColor, smoothstep(0.46, 0.495, reach(nearAt)));

  float facing = max(dot(normal, uSun), 0.0);
  float shadow = 1.0 - 0.12 * (1.0 - light(vPosition + normal * 18.0));
  color *= clamp(1.0 + 0.5 * (facing - uSun.y), 0.55, 1.10) * shadow;
  float distance = length(vPosition - uEye);
  color = mix(color, uSky, (1.0 - exp(-pow(distance / uHaze, 1.6))) * 0.92);
  outColor = vec4(min(color, 1.0), 1.0);
}"""

    /** 每段畫成螢幕上固定寬度的膠囊形. 深度略往鏡頭移近, 避免沒入地表. uDepth 為投影矩陣中計算深度的兩個係數. */
    const val ROUTE_VERTEX = """#version 300 es
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec3 aFrom;
layout(location = 2) in vec3 aTo;
uniform mat4 uCamera;
uniform vec2 uView;
uniform float uWidth;
uniform float uOutline;
uniform float uLift;
uniform float uReference;
uniform vec2 uDepth;
flat out vec2 vFrom;
flat out vec2 vTo;
flat out float vRadius;
const float NEAREST = 20.0;
void main() {
  vec4 a = uCamera * vec4(aFrom, 1.0);
  vec4 b = uCamera * vec4(aTo, 1.0);
  if (a.w < NEAREST && b.w < NEAREST) {
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
    vFrom = vec2(0.0);
    vTo = vec2(0.0);
    vRadius = 0.0;
    return;
  }
  if (a.w < NEAREST) a = mix(b, a, (b.w - NEAREST) / (b.w - a.w));
  if (b.w < NEAREST) b = mix(a, b, (a.w - NEAREST) / (a.w - b.w));
  vec2 p = (a.xy / a.w * 0.5 + 0.5) * uView;
  vec2 q = (b.xy / b.w * 0.5 + 0.5) * uView;
  float radius = uWidth * clamp(uReference / min(a.w, b.w), 0.62, 1.25) * 0.5 + uOutline;
  vec2 along = q - p;
  float size = length(along);
  along = size > 0.01 ? along / size : vec2(1.0, 0.0);
  vec2 across = vec2(-along.y, along.x);
  float reach = radius + 1.5;
  vec2 corner = mix(p - along * reach, q + along * reach, aCorner.x) + across * reach * (aCorner.y * 2.0 - 1.0);
  vFrom = p;
  vTo = q;
  vRadius = radius;
  float depth = max(mix(a.w, b.w, aCorner.x) - uLift, 12.0);
  gl_Position = vec4(corner / uView * 2.0 - 1.0, uDepth.x + uDepth.y / depth, 1.0);
}"""

    const val ROUTE_FRAGMENT = """#version 300 es
precision highp float;
flat in vec2 vFrom;
flat in vec2 vTo;
flat in float vRadius;
uniform vec4 uColor;
out vec4 outColor;
void main() {
  vec2 p = gl_FragCoord.xy - vFrom;
  vec2 along = vTo - vFrom;
  float t = clamp(dot(p, along) / max(dot(along, along), 1e-4), 0.0, 1.0);
  if (length(p - along * t) > vRadius) discard;
  outColor = vec4(uColor.rgb * uColor.a, uColor.a);
}"""

    /** 2D 的圖片. 座標為畫面的像素, 原點在左上角. */
    const val SPRITE_VERTEX = """#version 300 es
uniform vec4 uRect;
uniform vec2 uView;
out vec2 vAt;
void main() {
  vAt = vec2(float(gl_VertexID & 1), float(gl_VertexID >> 1));
  vec2 p = (uRect.xy + vAt * uRect.zw) / uView;
  gl_Position = vec4(p.x * 2.0 - 1.0, 1.0 - p.y * 2.0, 0.0, 1.0);
}"""

    /** 圖片的顏色已預乘透明度. */
    const val SPRITE_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vAt;
uniform sampler2D uImage;
uniform float uAlpha;
out vec4 outColor;
void main() {
  outColor = texture(uImage, vAt) * uAlpha;
}"""
}
