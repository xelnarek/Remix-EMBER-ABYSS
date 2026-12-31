package com.example.ember.desktop;
import org.joml.Matrix4f;
import org.joml.Vector4f;
public final class Matrix {
    private static Matrix4f m(float[] a,int off){return new Matrix4f().set(a,off);}
    private static void out(Matrix4f a,float[] b,int off){a.get(b,off);}
    public static void setIdentityM(float[] a,int o){out(new Matrix4f(),a,o);}
    public static void multiplyMM(float[] a,int ao,float[] b,int bo,float[] c,int co){out(m(b,bo).mul(m(c,co)),a,ao);}
    public static void multiplyMV(float[] a,int ao,float[] b,int bo,float[] c,int co){Vector4f v=m(b,bo).transform(new Vector4f(c[co],c[co+1],c[co+2],c[co+3]));a[ao]=v.x;a[ao+1]=v.y;a[ao+2]=v.z;a[ao+3]=v.w;}
    public static boolean invertM(float[] a,int ao,float[] b,int bo){Matrix4f v=m(b,bo);if(Math.abs(v.determinant())<1e-12f)return false;out(v.invert(),a,ao);return true;}
    public static void translateM(float[] a,int o,float x,float y,float z){out(m(a,o).translate(x,y,z),a,o);}
    public static void scaleM(float[] a,int o,float x,float y,float z){out(m(a,o).scale(x,y,z),a,o);}
    public static void rotateM(float[] a,int o,float deg,float x,float y,float z){out(m(a,o).rotate((float)Math.toRadians(deg),x,y,z),a,o);}
    public static void perspectiveM(float[] a,int o,float f,float r,float n,float z){out(new Matrix4f().perspective((float)Math.toRadians(f),r,n,z),a,o);}
    public static void orthoM(float[] a,int o,float l,float r,float b,float t,float n,float f){out(new Matrix4f().ortho(l,r,b,t,n,f),a,o);}
    public static void setLookAtM(float[] a,int o,float ex,float ey,float ez,float cx,float cy,float cz,float ux,float uy,float uz){out(new Matrix4f().lookAt(ex,ey,ez,cx,cy,cz,ux,uy,uz),a,o);}
}