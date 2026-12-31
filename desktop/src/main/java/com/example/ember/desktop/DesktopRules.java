package com.example.ember.desktop;

/** Logical desktop UI layout, raw mouse conversion, and bounded air acceleration. */
public final class DesktopRules {
 public static final int W=960,H=540;
 public record Button(int id,int x,int y,int w,int h) {}
 private static final Button[] MENU={new Button(1,116,170,728,56),new Button(2,116,243,350,48),new Button(3,494,243,350,48),new Button(4,116,303,350,48),new Button(5,494,303,350,48),new Button(6,116,363,350,48),new Button(7,494,363,350,48),new Button(8,116,423,350,36),new Button(9,494,423,350,36),new Button(15,116,466,350,36),new Button(16,494,466,350,36)};
 private static final Button[] PAUSE={new Button(1,218,250,524,46),new Button(10,218,310,524,46),new Button(15,218,370,524,46)};
 private static final Button[] CHOICE={new Button(11,116,145,728,67),new Button(12,116,230,728,67),new Button(13,116,315,728,67),new Button(14,290,407,380,42)};
 private static final Button[] DEAD={new Button(1,220,286,520,45),new Button(10,220,341,520,37)};
 private static final Button[] CLEARED={new Button(1,216,278,528,40),new Button(14,216,323,250,40),new Button(10,494,323,250,40)};
 private static final Button[] OPTIONS={new Button(20,116,145,350,48),new Button(21,494,145,350,48),new Button(22,116,205,350,48),new Button(23,494,205,350,48),new Button(24,116,265,350,48),new Button(25,494,265,350,48),new Button(26,116,325,350,48),new Button(27,494,325,350,48),new Button(29,218,408,524,46)};
 private static final Button[] CLASS={new Button(30,116,420,350,48),new Button(29,494,420,350,48)};
 private static final Button[] WORKSHOP={new Button(40,116,145,230,74),new Button(41,365,145,230,74),new Button(42,614,145,230,74),new Button(43,116,230,230,74),new Button(44,365,230,230,74),new Button(45,614,230,230,74),new Button(46,116,315,230,74),new Button(47,365,315,230,74),new Button(48,614,315,230,74),new Button(29,218,432,524,46)};
 public static Button[] buttons(int mode){return switch(mode){case 1->MENU;case 2->PAUSE;case 3->CHOICE;case 4->DEAD;case 5->CLEARED;case 6->OPTIONS;case 7->CLASS;case 8->WORKSHOP;default->new Button[0];};}
 public static double scale(int w,int h){return Math.min(w/(double)W,h/(double)H);}
 public static int viewW(int w,int h){return Math.max(1,(int)Math.round(scale(w,h)*W));}
 public static int viewH(int w,int h){return Math.max(1,(int)Math.round(scale(w,h)*H));}
 public static int buttonAt(int w,int h,double px,double py,int mode){if(w<1||h<1)return 0; double x=(px-(w-viewW(w,h))/2.0)*W/viewW(w,h), y=(py-(h-viewH(w,h))/2.0)*H/viewH(w,h);for(Button b:buttons(mode))if(x>=b.x&&x<b.x+b.w&&y>=b.y&&y<b.y+b.h)return b.id;return 0;}
 public static int projectedX(int w,int h,double x){if(w<1||h<1||!Double.isFinite(x))return Integer.MIN_VALUE;return (int)Math.round((x*w-(w-viewW(w,h))/2.0)*W/viewW(w,h));}
 public static int projectedY(int w,int h,double y){if(w<1||h<1||!Double.isFinite(y))return Integer.MIN_VALUE;return (int)Math.round((y*h-(h-viewH(w,h))/2.0)*H/viewH(w,h));}
 public static boolean damageVisible(int x,int y,int amount,float alpha){return amount>0&&Float.isFinite(alpha)&&alpha>.05f&&x>=24&&x<=W-24&&y>=78&&y<=H-100&&!(x<294&&y<210)&&!(x>710&&y<132);}
 public static float lookDelta(double dx){return (float)(Math.max(-1200,Math.min(1200,dx))*.65);}
 public static void airMomentum(float[] v,float wx,float wz,float speed,float dt){double len=Math.hypot(wx,wz);if(len<.001)return;wx/=len;wz/=len;float desired=Math.min(speed*.28f,4f);float add=desired-(v[0]*wx+v[1]*wz);if(add>0){float accel=Math.min(add,14.2f*desired*Math.min(.05f,Math.max(0,dt)));v[0]+=wx*accel;v[1]+=wz*accel;}float cap=Math.max(speed,Math.min(19.5f,speed*1.65f));double mag=Math.hypot(v[0],v[1]);if(mag>cap){v[0]*=cap/mag;v[1]*=cap/mag;}}
}
