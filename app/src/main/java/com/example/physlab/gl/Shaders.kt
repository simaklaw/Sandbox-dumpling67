package com.example.physlab.gl

object Shaders {

    const val BODY_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in mat4 aModel;
layout(location=6) in vec3 aColor;
layout(location=7) in vec3 aParams;
uniform mat4 uVP; uniform mat4 uLightVP;
out vec3 vW; out vec3 vN; out vec3 vC; out vec3 vP; out vec4 vL;
void main(){
  vec4 w = aModel * vec4(aPos,1.0);
  vW = w.xyz; vN = normalize(mat3(aModel) * aNormal);
  vC = aColor; vP = aParams; vL = uLightVP * w;
  gl_Position = uVP * w;
}"""

    const val BODY_FS = """#version 300 es
precision highp float;
in vec3 vW; in vec3 vN; in vec3 vC; in vec3 vP; in vec4 vL;
uniform vec3 uCam, uKeyDir, uKeyCol, uRimACol, uRimBCol, uRimAPos, uRimBPos;
uniform vec3 uFogCol, uSkyA, uSkyB, uSkyC, uGridCol, uFloorA, uFloorB;
uniform float uFog, uMode, uShadowOn, uGridOn;
uniform sampler2D uShadow; uniform vec2 uTexel;
out vec4 o;
vec3 sky(vec3 d){
  float h = clamp(d.y*0.5+0.5,0.0,1.0);
  return mix(uSkyA, mix(uSkyB,uSkyC,smoothstep(0.4,1.0,h)), smoothstep(0.0,0.55,h));
}
float shadowTerm(vec3 n){
  if(uShadowOn < 0.5) return 1.0;
  vec3 p = vL.xyz / max(vL.w,0.0001) * 0.5 + 0.5;
  if(p.z>1.0||p.x<0.002||p.x>0.998||p.y<0.002||p.y>0.998) return 1.0;
  float bias = max(0.0032*(1.0-dot(n,uKeyDir)), 0.0009);
  float s = 0.0;
  for(int y=-1;y<=1;y++) for(int x=-1;x<=1;x++){
    float d = texture(uShadow, p.xy + vec2(float(x),float(y))*uTexel).r;
    s += (p.z - bias > d) ? 0.0 : 1.0;
  }
  return s/9.0;
}
vec3 aces(vec3 x){ return clamp((x*(2.51*x+0.03))/(x*(2.43*x+0.59)+0.14),0.0,1.0); }
void main(){
  vec3 N = normalize(vN);
  vec3 V = normalize(uCam - vW);
  if(uMode > 0.5 && uMode < 1.5){
    float f = pow(1.0 - max(dot(N,V),0.0), 2.0);
    o = vec4(vC * (0.30 + f*1.6) * vP.z, 1.0); return;
  }
  vec3 base = vC;
  float rough = clamp(vP.x, 0.05, 1.0);
  float metal = vP.y;
  float extra = 0.0;
  if(uMode > 1.5){
    float r = length(vW.xz);
    float ring = pow(abs(sin(r*1.5708)), 26.0);
    float ang = atan(vW.z, vW.x);
    float spoke = pow(abs(sin(ang*8.0)), 50.0) * smoothstep(15.5,2.0,r);
    base = mix(uFloorA, uFloorB, smoothstep(0.0,17.0,r));
    extra = (ring*0.5 + spoke*0.35) * uGridOn;
    rough = 0.55; metal = 0.35;
  }
  float shin = mix(200.0, 8.0, rough);
  float sh = shadowTerm(N);
  vec3 L = uKeyDir;
  float ndl = max(dot(N,L),0.0);
  vec3 H = normalize(L+V);
  float spec = pow(max(dot(N,H),0.0), shin) * (1.0-rough*0.65);
  vec3 col = base * uKeyCol * ndl * sh * 1.35;
  col += uKeyCol * spec * sh * (0.45 + metal*1.8);
  vec3 dA = uRimAPos - vW; float lA = length(dA); dA /= max(lA,0.001);
  float attA = 1.0/(1.0+0.018*lA*lA);
  col += base * uRimACol * max(dot(N,dA),0.0) * attA * 2.6;
  col += uRimACol * pow(max(dot(N,normalize(dA+V)),0.0), shin) * attA * 0.7;
  vec3 dB = uRimBPos - vW; float lB = length(dB); dB /= max(lB,0.001);
  float attB = 1.0/(1.0+0.018*lB*lB);
  col += base * uRimBCol * max(dot(N,dB),0.0) * attB * 2.4;
  col += uRimBCol * pow(max(dot(N,normalize(dB+V)),0.0), shin) * attB * 0.6;
  float fres = pow(1.0-max(dot(N,V),0.0), 4.0);
  col += base * (sky(N)*0.42 + 0.05);
  col += sky(reflect(-V,N)) * (0.10 + metal*0.55) * (1.0-rough*0.55);
  col += base * fres * 0.30;
  col += base * vP.z;
  col += uGridCol * extra;
  float dist = length(uCam - vW);
  float fog = 1.0 - exp(-uFog*uFog*dist*dist);
  col = mix(col, uFogCol, clamp(fog,0.0,1.0));
  o = vec4(aces(col*1.04), 1.0);
}"""

    const val DEPTH_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=2) in mat4 aModel;
uniform mat4 uLightVP;
void main(){ gl_Position = uLightVP * aModel * vec4(aPos,1.0); }"""

    const val DEPTH_FS = """#version 300 es
precision mediump float;
void main(){}"""

    const val FULL_VS = """#version 300 es
out vec2 vUv;
void main(){
  vec2 uv = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
  vUv = uv;
  gl_Position = vec4(uv*2.0-1.0, 0.0, 1.0);
}"""

    const val SKY_FS = """#version 300 es
precision highp float;
in vec2 vUv; out vec4 o;
uniform vec3 uSkyA, uSkyB, uSkyC, uGlow, uAccent;
uniform float uTime, uAspect;
void main(){
  float h = vUv.y;
  vec3 c = mix(uSkyA, mix(uSkyB,uSkyC,smoothstep(0.35,1.0,h)), smoothstep(0.0,0.62,h));
  c += uGlow * pow(max(0.0,1.0-abs(h-0.30)*3.0),2.0)*0.75;
  float a = sin(vUv.x*3.4+uTime*0.12)*0.5+0.5;
  float b = sin(vUv.x*1.7-uTime*0.08)*0.5+0.5;
  c += uAccent*0.075*smoothstep(0.35,0.95,h)*a*b;
  vec2 g = floor(vec2(vUv.x*uAspect, vUv.y)*190.0);
  float n = fract(sin(dot(g, vec2(12.9898,78.233)))*43758.5453);
  c += vec3(step(0.9972,n))*0.55*smoothstep(0.32,0.9,h);
  o = vec4(c,1.0);
}"""

    const val BRIGHT_FS = """#version 300 es
precision mediump float;
in vec2 vUv; out vec4 o;
uniform sampler2D uTex; uniform float uThresh;
void main(){
  vec3 c = texture(uTex, vUv).rgb;
  float l = dot(c, vec3(0.2126,0.7152,0.0722));
  o = vec4(c * smoothstep(uThresh, uThresh+0.22, l), 1.0);
}"""

    const val BLUR_FS = """#version 300 es
precision mediump float;
in vec2 vUv; out vec4 o;
uniform sampler2D uTex; uniform vec2 uDir;
void main(){
  vec3 s = texture(uTex, vUv).rgb * 0.227027;
  s += texture(uTex, vUv + uDir*1.3846).rgb * 0.316216;
  s += texture(uTex, vUv - uDir*1.3846).rgb * 0.316216;
  s += texture(uTex, vUv + uDir*3.2307).rgb * 0.070270;
  s += texture(uTex, vUv - uDir*3.2307).rgb * 0.070270;
  o = vec4(s,1.0);
}"""

    const val COMP_FS = """#version 300 es
precision mediump float;
in vec2 vUv; out vec4 o;
uniform sampler2D uScene, uBloom;
uniform float uStrength, uTime, uBloomOn;
uniform vec2 uRes;
void main(){
  vec3 c = texture(uScene, vUv).rgb;
  c += texture(uBloom, vUv).rgb * uStrength * uBloomOn;
  float d = distance(vUv, vec2(0.5,0.46));
  c *= smoothstep(1.10,0.32,d)*0.34+0.66;
  float n = fract(sin(dot(vUv*uRes, vec2(12.9898,78.233))+uTime)*43758.5453);
  c += (n-0.5)*0.022;
  o = vec4(clamp(c,0.0,1.0),1.0);
}"""

    const val POINT_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aColor;
layout(location=2) in float aSize;
layout(location=3) in float aLife;
uniform mat4 uVP; uniform float uScale;
out vec3 vC; out float vL;
void main(){
  vec4 cp = uVP * vec4(aPos,1.0);
  gl_Position = cp;
  gl_PointSize = clamp(aSize*uScale/max(cp.w,0.2), 1.0, 96.0);
  vC = aColor; vL = aLife;
}"""

    const val POINT_FS = """#version 300 es
precision mediump float;
in vec3 vC; in float vL; out vec4 o;
void main(){
  float d = length(gl_PointCoord - vec2(0.5))*2.0;
  float a = smoothstep(1.0,0.0,d);
  o = vec4(vC*a*a*vL, 1.0);
}"""

    const val LINE_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aColor;
uniform mat4 uVP;
out vec3 vC;
void main(){ gl_Position = uVP*vec4(aPos,1.0); vC = aColor; }"""

    const val LINE_FS = """#version 300 es
precision mediump float;
in vec3 vC; out vec4 o;
void main(){ o = vec4(vC,1.0); }"""
}
