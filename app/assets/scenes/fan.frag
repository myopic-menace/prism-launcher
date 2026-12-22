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
vec3 scene(vec2 p){vec3 col=sky(p.y),b0=col;vec2 q=p-vec2(296.,506.);float r=length(q)/.47,a=atan(q.x,-q.y);
for(int i=0;i<7;i++){float f=float(i),an=radians(mix(-26.+f*5.,24.-(6.-f)*15.,u));float ph=a-an;ph=mod(ph+PI,2.*PI)-PI;float t=r/1000.;
float d=r*sin(clamp(.42*pow(t,1.6)-.16-ph,-1.5,1.5));float dp=max(d,0.);float tip=1000.-.00042*pow(max(d-60.,0.),2.)-30.*exp(-dp/26.);
vec3 c=pal(f/6.);float body=(.98*exp(-dp/88.)+.34*exp(-dp/250.))*(.2+.95*pow(min(t,1.),1.3));body*=1.+.05*(ns(vec2(ph*90.,f))-.5);
vec3 l=body*c+NAVY*.75*exp(-dp/320.);float k=exp(-dp/120.);l*=k+(1.-k)*(c*c*1.15+.1);
l+=(.55*exp(-dp/2.2)*clamp(t*1.4-.15,0.,1.)+.3*exp(-max(tip-r,0.)/2.4)*exp(-dp/160.))*(.6+.4*c);
float al=smoothstep(-1.,1.5,tip-r)*smoothstep(-1.2,1.2,d)*.96*exp(-pow(dp/330.,2.))*clamp((t-.04)/.22,0.,1.);
float sh=.62*exp(-max(-d,0.)/34.)*step(d,0.)*clamp((tip+10.-r)/60.,0.,1.)*clamp((t-.1)/.3,0.,1.);
if(abs(ph)>1.9){al=0.;sh=0.;}
col*=1.-sh;col=mix(col,l,al);}
return mix(col,b0,smoothstep(530.,680.,p.y));}
void main(){
  // 412 units across the screen on any phone, y down; a taller screen just adds black at the bottom
  vec2 p=vec2(gl_FragCoord.x,R.y-gl_FragCoord.y)*412./R.x;
  vec3 c=scene(p);c+=(h2(gl_FragCoord.xy)-.5)/150.;o=vec4(clamp(c,0.,1.),1.);}
