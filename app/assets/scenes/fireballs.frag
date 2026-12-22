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
float rf(vec2 x){float a=.5,s=0.;for(int i=0;i<4;i++){float n=1.-abs(2.*ns(x)-1.);s+=a*n*n;x=rot(.6)*x*2.05+3.1;a*=.5;}return s;}
vec3 field(vec2 p){return stars(p,6.,.93,.42)+stars(p+300.,11.,.93,.8)+stars(p+700.,29.,.86,1.1);}
vec3 streak(vec2 p,vec2 hd,vec2 d,float L,float w,float b,float hue,float sd){if(L<1.)return vec3(0.);vec2 q=p-hd;float x=-dot(q,d),y=dot(q,vec2(-d.y,d.x));float k=x/L;vec3 c=vec3(0.);
if(k>-.05&&k<1.){float kk=clamp(k,0.,1.);float fade=pow(1.-kk,1.55);float ww=w*(.30+.95*pow(1.-kk,.8))*smoothstep(-2.5*w,3.*w,x);float fl=.72+.5*ns(vec2(x*.055,sd))+.35*ns(vec2(x*.2,sd+3.));
vec3 t=mix(mix(A1,vec3(.55,1.,.86),.5),A2,smoothstep(.06,.34,kk+hue*.12));t=mix(t,mix(A3,vec3(.86,.5,1.),.45),smoothstep(.34,.92,kk));float on=smoothstep(-1.6*w,1.*w,x);
c+=mix(t,vec3(1.),.72*exp(-kk*7.))*fade*fl*on*exp(-y*y/(ww*ww+.12))*1.25;float on2=smoothstep(-2.*w,14.*w,x);c+=deep(t,1.3)*fade*mix(on,on2,.6)*.30*exp(-abs(y)/(w*3.2+.6));c+=deep(t,1.6)*fade*on2*on2*.10*exp(-abs(y)/(w*11.));}
float r=length(q);c+=(vec3(1.)*1.7*exp(-r*r/(w*w*2.2))+A1*.60*exp(-r/(w*2.6))+deep(A2,1.3)*.20*exp(-r/(w*10.)));return c*b;}
float ridge(float x,float a,float s){return a*(.62*ns(vec2(x/104.+s,3.))+.25*ns(vec2(x/37.+s,6.))+.10*ns(vec2(x/13.,s+2.))+.04*ns(vec2(x/4.5,s+8.)));}

/* a fireball: burning trail, sparks, bright head. z scales the whole thing */
vec3 fireball(vec2 p,vec2 hd,vec2 d,float z,float b,float sd){vec2 q=(p-hd)/z;float x=-dot(q,d),y=dot(q,vec2(-d.y,d.x));vec3 col=vec3(0.);float dh=length(q);
if(x>-14.&&x<470.&&abs(y)<120.){float k=clamp(x/440.,0.,1.);float w=3.+x*.070;float turb=(fbm(vec2(x*.020,y*.05)+vec2(2.+sd,7.))-.5)*w*2.;float wy=y+turb*smoothstep(8.,150.,x);float wisps=rf(vec2(x*.0125+3.+sd,wy*.088/(1.+x*.004)));float on=smoothstep(-6.,10.,x);
vec3 t=mix(A1,A2,smoothstep(.02,.28,k));t=mix(t,mix(A3,vec3(.80,.42,1.),.5),smoothstep(.24,.8,k));float fd=pow(1.-k,1.25);col+=deep(t,1.35)*on*exp(-wy*wy/(w*w*1.1))*(.05+2.7*wisps*wisps*wisps+.5*wisps)*fd*1.2;col+=deep(t,1.8)*smoothstep(-4.,70.,x)*exp(-abs(y)/(w*2.2+4.))*.17*fd;
for(int i=0;i<20;i++){float f=float(i)+sd*31.;float sx=pow(h1(f+2.),1.25)*290.+10.;float sy=(h1(f+5.)-.5)*(8.+sx*.32);float sl=5.+20.*h1(f+8.);vec2 sq=vec2(x-sx,y-sy);float br=pow(1.-sx/320.,1.1)*(.3+.9*h1(f+11.));float a=step(0.,sq.x)*smoothstep(sl,0.,sq.x);col+=mix(vec3(1.),A1,.45)*br*(a*exp(-sq.y*sq.y/.55)*.8+1.1*exp(-dot(sq,sq)/1.1)+.10*exp(-length(sq)/3.5));}}
col+=streak(q,vec2(0.),d,455.,4.4,1.08,0.,1.+sd);float bow=exp(-pow(length(vec2(x-9.,y*1.05))-12.5,2.)/5.)*smoothstep(8.,-6.,x);col+=A1*bow*.5+vec3(1.)*1.3*exp(-dh*dh/42.)+mix(A1,vec3(1.),.4)*.5*exp(-dh/10.);
vec2 e=abs(q);col+=mix(A1,vec3(1.),.5)*(.34*exp(-e.y*.75-e.x*.034)+.15*exp(-e.x*.75-e.y*.05));return col*b;}
vec3 scene(vec2 p){const float hz=350.;vec2 w=p;float re=1.;if(p.y>hz){float dy=p.y-hz;w.y=hz-dy*1.16;w.x+=(1.2+dy*.045)*sin(p.y*.62+3.*ns(vec2(p.x/60.,p.y/9.)))+(5.+dy*.05)*(ns(vec2(p.x/40.,p.y/2.6))-.5);re=.62*exp(-dy/120.);}
float lit=smoothstep(.12,1.,u);vec3 col=mix(vec3(.006,.011,.034),vec3(.026,.046,.112),smoothstep(0.,hz,w.y))+field(w)*mix(1.,.85,lit);
vec3 au=vec3(0.);for(int i=0;i<2;i++){float f=float(i),z=(1.-u)*(1.1+f*.5);float x=w.x/412.;float fold=.15*sin(x*4.6+f*2.3+z+.8)+.06*sin(x*11.+f-z);float base=314.-f*40.+24.*sin(x*4.+f*2.2+z*.8+1.9)+10.*sin(x*9.+f+z);float s=x+fold;float st=.34+.85*ns(vec2(s*32.+f*9.,.5+z))*ns(vec2(s*8.+f*4.,2.))+.30*ns(vec2(s*110.,f));float dy=base-w.y;float tall=mix(70.,118.,u)*(.7+.6*ns(vec2(s*6.+f*3.,1.)));
float v=smoothstep(-8.,12.,dy)*exp(-max(dy,0.)/tall)*(1.+.6*exp(-max(dy,0.)/15.));vec3 t=mix(deep(A1,1.9),mix(deep(A2,2.2),deep(A3,2.),clamp(x*1.1+f*.2-.2,0.,1.)),smoothstep(0.,95.,dy));au+=t*v*st*(.62-.12*f);}col+=au*.40;
vec2 d1=normalize(vec2(-.80,.60)),d2=normalize(vec2(-.77,.64)),d3=normalize(vec2(-.83,.56));vec2 e1=vec2(132.,226.);vec2 h1_=e1-d1*(1.-u)*470.;col+=fireball(w,h1_,d1,.94,1.,0.);float g2=smoothstep(.10,1.,u);if(p.y<hz)col+=fireball(w,vec2(330.,196.)-d2*(1.-g2)*300.,d2,.44,.92*smoothstep(0.,.1,g2),1.);
vec3 gl=deep(A2,1.9)*.27*exp(-length(w-e1)/125.)+deep(A1,1.8)*.15*exp(-length(w-e1)/50.);col+=gl*lit;
float s1=smoothstep(.30,.85,u),s2=smoothstep(.45,.95,u),s3=smoothstep(.20,.75,u);if(p.y<hz)col+=streak(w,vec2(46.,98.)-d3*(1.-s1)*90.,d3,104.*s1,1.35,.74*s1,.3,4.)+streak(w,vec2(214.,60.)-d1*(1.-s3)*80.,d1,84.*s3,1.0,.58*s3,.6,6.)+streak(w,vec2(238.,262.)-d2*(1.-s2)*60.,d2,62.*s2,.85,.46*s2,.2,8.)+streak(w,vec2(36.,214.)-d2*(1.-s2)*50.,d2,50.*s2,.75,.40*s2,.8,9.)+streak(w,vec2(392.,92.)-d1*(1.-s1)*60.,d1,60.*s1,.8,.44*s1,.5,3.);
float cb=smoothstep(250.,322.,w.y+16.*sin(w.x/74.+1.))*smoothstep(hz+2.,hz-14.,w.y);float cn=fbm(vec2(w.x*.0105+1.,w.y*.034)+4.);float cd=smoothstep(.36,.64,cn)*cb;float up=max(fbm(vec2(w.x*.0105+1.+.03,w.y*.034-.05)+4.)-cn,0.);vec3 cc=vec3(.018,.031,.074)+deep(A2,1.6)*.07+au*.40*.35+(deep(A1,1.3)*1.9*exp(-length((w-h1_)*vec2(.8,1.))/88.)+deep(A2,1.6)*.75*exp(-length(w-h1_)/185.))*lit*(.42+3.2*up+.55*(1.-cd));col=mix(col,cc,cd*.80);
col=tone(col,1.7)*1.08;float x=p.x;float r1=hz-3.-ridge(x+30.,88.,5.2);float r2=hz-1.-ridge(x+30.+140.,40.,9.4);float rm=hz+(hz-r1)*.86,rm2=hz+(hz-r2)*.86;float ll=lit*exp(-length(p-h1_)/98.);vec3 mt=vec3(.013,.023,.054)+deep(A1,1.7)*.20*ll*smoothstep(r1+30.,r1,p.y);
if(p.y<hz){col=mix(col,mt,smoothstep(r1-.7,r1+.7,p.y));col=mix(col,vec3(.005,.009,.023),smoothstep(r2-.7,r2+.7,p.y));}
else{float dy=p.y-hz;vec3 wa=col*re;wa=mix(wa,vec3(.007,.012,.030),smoothstep(rm+5.,rm-5.,p.y)*.86);float gx=(p.x-h1_.x)/(10.+dy*.30);float spark=pow(ns(vec2(p.x/9.,p.y/1.5)),2.2);wa+=deep(A1,1.15)*lit*exp(-gx*gx)*spark*.85*exp(-dy/92.)*smoothstep(0.,26.,dy);wa+=vec3(.003,.006,.016);col=wa;}
col+=A1*.13*exp(-abs(p.y-hz)/1.1)*(.3+.7*lit*exp(-abs(p.x-h1_.x)/110.));return mix(col,vec3(.001,.002,.006),smoothstep(470.,650.,p.y));}
void main(){
  // 412 units across the screen on any phone, y down; a taller screen just adds black at the bottom
  vec2 p=vec2(gl_FragCoord.x,R.y-gl_FragCoord.y)*412./R.x;
  vec3 c=scene(p);c+=(h2(gl_FragCoord.xy)-.5)/150.;o=vec4(clamp(c,0.,1.),1.);}
