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
vec3 scene(vec2 p){vec3 col=mix(vec3(.006,.012,.036),sky(p.y),.7);vec2 c=vec2(292.,236.);vec2 q=p-c;float r=length(q),a=atan(q.y,q.x)+PI;col+=deep(A2,2.6)*.20*exp(-r/150.);col+=deep(A3,2.4)*.12*exp(-length(p-vec2(80.,470.))/170.);
float st=3.6;float id0=floor(r/st);for(int j=-1;j<=1;j++){float id=id0+float(j);if(id<1.)continue;float rr=(id+.5+.5*(h1(id*1.7)-.5))*st;float n=1.+floor(h1(id+.3)*min(3.,1.+id/22.));
for(int k=0;k<4;k++){float kf=float(k);if(kf>=n)break;float sd=id*7.13+kf*3.7;float a0=h1(sd)*2.*PI;float len=mix(.004,.45+.75*h1(sd+1.),u);float x=mod(a-a0,2.*PI);float head=x*r;float in_=smoothstep(len+1.2/r,len,x)*smoothstep(0.,1./r,x);
float b=pow(h1(sd+2.),2.4);float w=.42+.62*b;float dd=abs(r-rr);float tail=mix(1.,.18+.82*pow(x/len,1.4),u);vec3 t=mix(vec3(1.),pal(h1(sd+4.)),.82);
col+=t*(.16+.95*b)*in_*tail*exp(-dd*dd/(w*w))*1.05;float dx=min(abs(x-len),2.*PI-abs(x-len))*r;col+=t*(.25+.9*b)*exp(-(dd*dd+dx*dx)/(.8+1.6*b));}}
return col*(1.-.86*smoothstep(500.,760.,p.y));}
void main(){
  // 412 units across the screen on any phone, y down; a taller screen just adds black at the bottom
  vec2 p=vec2(gl_FragCoord.x,R.y-gl_FragCoord.y)*412./R.x;
  vec3 c=scene(p);c+=(h2(gl_FragCoord.xy)-.5)/150.;o=vec4(clamp(c,0.,1.),1.);}
