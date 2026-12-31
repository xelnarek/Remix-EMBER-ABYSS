import com.example.ember.desktop.DesktopRules;
public class DesktopRulesTest {
 public static void main(String[] args) {
  check(DesktopRules.buttonAt(1920,1080,200,334,1)==1,"start hit at 1080p");
  check(DesktopRules.buttonAt(2560,1080,520,334,1)==1,"ultrawide centered button");
  check(DesktopRules.buttonAt(2560,1080,10,390,1)==0,"outside viewport");
  check(Math.abs(DesktopRules.lookDelta(400)*.0042-1.092)<.002,"usable look delta");
  check(DesktopRules.lookDelta(20000)==DesktopRules.lookDelta(1200),"bounded delta");
  float[] v={12,0}; DesktopRules.airMomentum(v,0,1,10,.016f); check(v[0]>11.9&&v[1]>0,"air strafing preserves momentum");
  float[] n={10,0}; DesktopRules.airMomentum(n,0,0,10,.016f); check(n[0]==10&&n[1]==0,"neutral glide");
  for(int i=0;i<1000;i++)DesktopRules.airMomentum(v,0,1,10,.016f);check(Math.hypot(v[0],v[1])<=16.51,"bounded momentum");
  check(DesktopRules.buttonAt(1920,1080,200,720,1)==15,"options click");
  check(DesktopRules.buttonAt(1920,1080,200,528,1)==16,"class card click");
  check(DesktopRules.buttonAt(1920,1080,330,330,6)==20,"options assist click");
  check(DesktopRules.buttonAt(1920,1080,330,330,8)==40,"workshop slot click");
  check(DesktopRules.projectedX(2560,1080,.5)==480,"ultrawide center projection");
  check(DesktopRules.projectedX(2560,1080,.125)==0,"ultrawide safe edge projection");
  check(DesktopRules.projectedY(1920,1200,.05)==0,"tall screen safe edge projection");
  check(DesktopRules.damageVisible(480,270,24,1f),"valid damage label");
  check(!DesktopRules.damageVisible(50,80,24,1f)&&!DesktopRules.damageVisible(480,270,0,1f),"HUD occlusion and zero damage skipped");
  check(!DesktopRules.damageVisible(480,270,24,Float.NaN),"reject invalid alpha");
  check(DesktopRules.buttonAt(1920,1080,200,432,1)==52,"survival menu");
  check(DesktopRules.buttonAt(1920,1080,200,624,1)==30,"workshop menu");
  check(DesktopRules.buttonAt(1920,1080,200,816,1)==53,"quit menu");
  check(DesktopRules.buttonAt(1920,1080,300,330,9)==60,"campaign first stage");
  check(DesktopRules.buttonAt(1920,1080,1500,650,9)==68,"campaign ninth stage");
  check(DesktopRules.buttonAt(1920,1080,600,820,10)==29,"quit cancel");
  System.out.println("24 desktop rules PASS");
 }
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
}
