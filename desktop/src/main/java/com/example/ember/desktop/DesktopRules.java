package com.example.ember.desktop;

/** Logical desktop UI layout, raw mouse conversion, and bounded air acceleration. */
public final class DesktopRules {
 public static final int W=960,H=540;
 public record Button(int id,int x,int y,int w,int h) {}
 private static final Button[] MENU={new Button(1,116,170,728,56),new Button(2,116,243,350,48),new Button(3,494,243,350,48),new Button(4,116,303,350,48),new Button(5,494,303,350,48),new Button(6,116,363,350,48),new Button(7,494,363,350,48),new Button(8,116,423,350,36),new Button(9,494,423,350,36)};
 private static final Button[] PAUSE={new Button(1,218,250,524,46),new Button(10,218,310,524,46)};
 private static final Button[] CHOICE={new Button(11,116,145,728,67),new Button(12,116,230,728,67),new Button(13,116,315,728,67),new Button(14,290,407,380,42)};
 private static final Button[] DEAD={new Button(1,220,286,520,45),new Button(10,220,341,520,37)};
 private static final Button[] CLEARED={new Button(1,216,278,528,40),new Button(14,216,323,250,40),new Button(10,494,323,250,40)};
 public static Button[] buttons(int mode){return switch(mode){case 1->MENU;case 2->PAUSE;case 3->CHOICE;case 4->DEAD;case 5->CLEARED;default->new Button[0];};}
 public static double scale(int w,int h){return Math.min(w/(double)W,h/(double)H);}
 public static int viewW(int w,int h){return Math.max(1,(int)Math.round(scale(w,h)*W));}
 public static int viewH(int w,int h){return Math.max(1,(int)Math.round(scale(w,h)*H));}
 public static int buttonAt(int w,int h,double px,double py,int mode){if(w<1||h<1)return 0; double x=(px-(w-viewW(w,h))/2.0)*W/viewW(w,h), y=(py-(h-viewH(w,h))/2.0)*H/viewH(w,h);for(Button b:buttons(mode))if(x>=b.x&&x<b.x+b.w&&y>=b.y&&y<b.y+b.h)return b.id;return 0;}
 public static float lookDelta(double dx){return (float)(Math.max(-1200,Math.min(1200,dx))*.65);}
 public static void airMomentum(float[] v,float wx,float wz,float speed,float dt){double len=Math.hypot(wx,wz);if(len<.001)return;wx/=len;wz/=len;float desired=Math.min(speed*.28f,4f);float add=desired-(v[0]*wx+v[1]*wz);if(add>0){float accel=Math.min(add,14.2f*desired*Math.min(.05f,Math.max(0,dt)));v[0]+=wx*accel;v[1]+=wz*accel;}float cap=Math.max(speed,Math.min(19.5f,speed*1.65f));double mag=Math.hypot(v[0],v[1]);if(mag>cap){v[0]*=cap/mag;v[1]*=cap/mag;}}
}
