package com.example.ember.desktop;

/** Logical desktop UI layout, raw mouse conversion, and bounded air acceleration. */
public final class DesktopRules {
 public static final int W=960,H=540;
 public record Button(int id,int x,int y,int w,int h) {}
 private static final Button[] MENU={new Button(1,52,145,332,44),new Button(52,52,194,332,44),new Button(16,52,243,332,44),new Button(30,52,292,332,44),new Button(15,52,341,332,44),new Button(53,52,390,332,44)};
 private static final Button[] PAUSE={new Button(1,218,250,524,46),new Button(10,218,310,524,46),new Button(15,218,370,524,46)};
 private static final Button[] CHOICE={new Button(11,116,145,728,67),new Button(12,116,230,728,67),new Button(13,116,315,728,67),new Button(14,290,407,380,42)};
 private static final Button[] DEAD={new Button(1,220,286,520,45),new Button(10,220,341,520,37)};
 private static final Button[] CLEARED={new Button(1,216,278,528,40),new Button(14,216,323,250,40),new Button(10,494,323,250,40)};
 private static final Button[] OPTIONS={new Button(20,116,145,350,48),new Button(21,494,145,350,48),new Button(22,116,205,350,48),new Button(23,494,205,350,48),new Button(24,116,265,350,48),new Button(25,494,265,350,48),new Button(26,116,325,350,48),new Button(27,494,325,350,48),new Button(5,116,385,136,35),new Button(7,264,385,136,35),new Button(17,412,385,136,35),new Button(8,560,385,136,35),new Button(9,708,385,136,35),new Button(29,218,452,524,38)};
 private static final Button[] CLASS={new Button(31,116,420,130,48),new Button(32,255,420,130,48),new Button(4,394,420,220,48),new Button(29,623,420,221,48)};
 private static final Button[] WORKSHOP={new Button(40,116,145,230,74),new Button(41,365,145,230,74),new Button(42,614,145,230,74),new Button(43,116,230,230,74),new Button(44,365,230,230,74),new Button(45,614,230,230,74),new Button(46,116,315,230,74),new Button(47,365,315,230,74),new Button(48,614,315,230,74),new Button(29,218,432,524,46)};
 private static final Button[] CAMPAIGN={new Button(60,116,145,230,74),new Button(61,365,145,230,74),new Button(62,614,145,230,74),new Button(63,116,230,230,74),new Button(64,365,230,230,74),new Button(65,614,230,230,74),new Button(66,116,315,230,74),new Button(67,365,315,230,74),new Button(68,614,315,230,74),new Button(29,116,432,350,46),new Button(69,494,432,350,46)};
 private static final Button[] EXIT={new Button(29,218,385,250,48),new Button(54,492,385,250,48)};
 private static final Button[] ARSENAL={new Button(80,116,145,194,44),new Button(81,324,145,194,44),new Button(82,116,193,194,44),new Button(83,324,193,194,44),new Button(84,116,241,194,44),new Button(85,324,241,194,44),new Button(86,116,289,194,44),new Button(87,324,289,194,44),new Button(88,116,337,194,44),new Button(89,324,337,194,44),new Button(90,116,385,194,44),new Button(91,324,385,194,44),new Button(92,540,385,304,44),new Button(93,540,437,147,44),new Button(29,697,437,147,44)};
 private static final Button[] SYNERGIES={new Button(94,116,437,220,44),new Button(95,494,437,220,44),new Button(29,724,437,120,44)};
 public static Button[] buttons(int mode){return switch(mode){case 1->MENU;case 2->PAUSE;case 3->CHOICE;case 4->DEAD;case 5->CLEARED;case 6->OPTIONS;case 7->CLASS;case 8->WORKSHOP;case 9->CAMPAIGN;case 10->EXIT;case 11->ARSENAL;case 12->SYNERGIES;default->new Button[0];};}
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
