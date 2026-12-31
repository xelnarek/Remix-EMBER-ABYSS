import com.example.ember.desktop.DesktopRules;
public class DesktopRulesTest {
 public static void main(String[] args) {
  check(DesktopRules.buttonAt(1920,1080,330,390,1)==1,"start hit at 1080p");
  check(DesktopRules.buttonAt(2560,1080,650,390,1)==1,"ultrawide centered button");
  check(DesktopRules.buttonAt(2560,1080,10,390,1)==0,"outside viewport");
  check(Math.abs(DesktopRules.lookDelta(400)*.0042-1.092)<.002,"usable look delta");
  check(DesktopRules.lookDelta(20000)==DesktopRules.lookDelta(1200),"bounded delta");
  float[] v={12,0}; DesktopRules.airMomentum(v,0,1,10,.016f); check(v[0]>11.9&&v[1]>0,"air strafing preserves momentum");
  float[] n={10,0}; DesktopRules.airMomentum(n,0,0,10,.016f); check(n[0]==10&&n[1]==0,"neutral glide");
  for(int i=0;i<1000;i++)DesktopRules.airMomentum(v,0,1,10,.016f);check(Math.hypot(v[0],v[1])<=16.51,"bounded momentum");
  System.out.println("8 desktop rules PASS");
 }
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
}
