#version 300 es
precision highp float;
uniform vec2 R;uniform float u;out vec4 o;
const float PI=3.14159265;
const vec3 A1=vec3(.729,.973,.941),A2=vec3(.706,.753,1.),A3=vec3(.894,.753,.957),NAVY=vec3(.035,.065,.17);
vec3 pal(float t){t=clamp(t,0.,1.);return t<.5?mix(A1,A2,t*2.):mix(A2,A3,t*2.-1.);}
vec3 deep(vec3 c,float k){return pow(c,vec3(k));}
float h1(float n){return fract(sin(n*127.1)*43758.5453);}
float h2(vec2 n){return fract(sin(dot(n,vec2(127.1,311.7)))*43758.5453);}
float ns(vec2 x){vec2 i=floor(x),f=fract(x);f=f*f*(3.-2.*f);return mix(mix(h2(i),h2(i+vec2(1,0)),f.x),mix(h2(i+vec2(0,1)),h2(i+vec2(1,1)),f.x),f.y);}
mat2 rot(float a){float c=cos(a),s=sin(a);return mat2(c,-s,s,c);}
vec3 stars(vec2 p,float S,float cut,float amt){vec2 g=floor(p/S);vec2 sp=(g+.15+.7*vec2(h2(g+3.),h2(g+7.)))*S;float k=h2(g+5.);return step(cut,h2(g))*exp(-dot(p-sp,p-sp)/(.35+.9*k*k))*(.25+.75*k)*mix(A2,A1,h2(g+9.))*amt;}
float fbm(vec2 x){return .5*ns(x)+.27*ns(x*2.1+7.)+.15*ns(x*4.3+3.)+.08*ns(x*8.7+1.);}
vec3 tone(vec3 c,float k){float m=max(c.r,max(c.g,c.b));return c*(1.-exp(-m*k))/max(m,.001);}
vec3 sky(float y){float t=y/915.;vec3 a=vec3(.016,.035,.102),b=vec3(.078,.122,.22),c=vec3(0.,.004,.012);return t<.55?mix(a,b,t/.55):mix(b,c,smoothstep(.55,.88,t));}
vec3 scene(vec2 p){float hz=430.;vec2 w=p;float refl=1.;if(p.y>hz){w.y=hz-(p.y-hz)*1.35;w.x+=3.*sin(p.y*.55)+5.*(ns(vec2(p.x/40.,p.y/3.))-.5);refl=.42*exp(-(p.y-hz)/95.);}
vec3 c=mix(vec3(.008,.015,.045),vec3(.03,.055,.13),smoothstep(0.,hz,w.y));vec2 g=floor(w/8.);vec2 sp=(g+.15+.7*vec2(h2(g+3.),h2(g+7.)))*8.;c+=step(.965,h2(g))*exp(-dot(w-sp,w-sp)/.6)*.5*h2(g+5.);
for(int i=0;i<3;i++){float f=float(i),z=(1.-u)*(1.4+f*.5);float x=w.x/412.;float fold=.16*sin(x*5.2+f*2.+z)+.07*sin(x*11.+f*1.3-z*1.6);float base=352.-f*62.+46.*sin(x*4.1+f*2.4+z*.8)+19.*sin(x*9.3+f+z);
float s=(x+fold)*1.;float st=.38+.75*ns(vec2(s*34.+f*9.,.5+z))*ns(vec2(s*9.+f*4.,2.))+.32*ns(vec2(s*110.,f));float dy=base-w.y;float tall=mix(120.,210.,u)*(.7+.6*ns(vec2(s*6.+f*3.,1.)));
float v=smoothstep(-7.,10.,dy)*exp(-max(dy,0.)/tall)*(1.+.9*exp(-max(dy,0.)/16.));vec3 t=mix(deep(A1,1.7),mix(deep(A2,2.2),deep(A3,2.),clamp(x*1.1+f*.2-.2,0.,1.)),smoothstep(0.,150.,dy));c+=t*v*st*(.78-.17*f)*mix(.72,1.,u);}
c=1.-exp(-c*1.25);float m=hz-9.-30.*ns(vec2(p.x/46.,1.))-13.*ns(vec2(p.x/15.,7.));float mm=hz+(hz-m)*.7;if(p.y<hz)c=mix(c,vec3(.010,.017,.042),smoothstep(m-.8,m+.8,p.y));
else{c*=refl;c+=sky(p.y)*.35;c=mix(c,vec3(.008,.013,.032),smoothstep(mm+3.,mm-3.,p.y)*.8);}return mix(c,sky(p.y)*.7,smoothstep(540.,700.,p.y));}
void main(){
  // 412 units across the screen on any phone, y down; a taller screen just adds black at the bottom
  vec2 p=vec2(gl_FragCoord.x,R.y-gl_FragCoord.y)*412./R.x;
  vec3 c=scene(p);c+=(h2(gl_FragCoord.xy)-.5)/150.;o=vec4(clamp(c,0.,1.),1.);}
