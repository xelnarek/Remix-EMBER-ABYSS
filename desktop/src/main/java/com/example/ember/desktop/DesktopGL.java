package com.example.ember.desktop;
import org.lwjgl.opengl.GL33C;
import java.nio.*;
import java.util.Arrays;
public final class DesktopGL extends GL33C {
    public static void glGenBuffers(int n,int[] out,int off){for(int i=0;i<n;i++)out[off+i]=GL33C.glGenBuffers();}
    public static void glGenVertexArrays(int n,int[] out,int off){for(int i=0;i<n;i++)out[off+i]=GL33C.glGenVertexArrays();}
    public static void glGenTextures(int n,int[] out,int off){for(int i=0;i<n;i++)out[off+i]=GL33C.glGenTextures();}
    public static void glGenFramebuffers(int n,int[] out,int off){for(int i=0;i<n;i++)out[off+i]=GL33C.glGenFramebuffers();}
    public static void glGenRenderbuffers(int n,int[] out,int off){for(int i=0;i<n;i++)out[off+i]=GL33C.glGenRenderbuffers();}
    public static void glDeleteBuffers(int n,int[] a,int o){for(int i=0;i<n;i++)GL33C.glDeleteBuffers(a[o+i]);}
    public static void glDeleteVertexArrays(int n,int[] a,int o){for(int i=0;i<n;i++)GL33C.glDeleteVertexArrays(a[o+i]);}
    public static void glDeleteTextures(int n,int[] a,int o){for(int i=0;i<n;i++)GL33C.glDeleteTextures(a[o+i]);}
    public static void glDeleteFramebuffers(int n,int[] a,int o){for(int i=0;i<n;i++)GL33C.glDeleteFramebuffers(a[o+i]);}
    public static void glDeleteRenderbuffers(int n,int[] a,int o){for(int i=0;i<n;i++)GL33C.glDeleteRenderbuffers(a[o+i]);}
    public static void glBufferData(int t,int size,Buffer b,int u){
        if(b instanceof FloatBuffer f)GL33C.glBufferData(t,f,u);
        else if(b instanceof IntBuffer i)GL33C.glBufferData(t,i,u);
        else if(b instanceof ByteBuffer by)GL33C.glBufferData(t,by,u);
        else throw new IllegalArgumentException("Unsupported buffer type");
    }
    public static void glDrawElements(int m,int n,int t,int offset){GL33C.glDrawElements(m,n,t,(long)offset);}
    public static void glVertexAttribPointer(int i,int n,int t,boolean norm,int stride,int offset){GL33C.glVertexAttribPointer(i,n,t,norm,stride,(long)offset);}
    public static void glDrawBuffers(int n,int[] a,int o){GL33C.glDrawBuffers(Arrays.copyOfRange(a,o,o+n));if(n==1&&a[o]==GL_NONE)GL33C.glReadBuffer(GL_NONE);}
    public static void glGetFloatv(int p,float[] out,int off){out[off]=GL33C.glGetFloat(p);}
    public static void glUniform1fv(int l,int n,float[] a,int o){GL33C.glUniform1fv(l,Arrays.copyOfRange(a,o,o+n));}
    public static void glUniform3fv(int l,int n,float[] a,int o){GL33C.glUniform3fv(l,Arrays.copyOfRange(a,o,o+n*3));}
    public static void glUniform4fv(int l,int n,float[] a,int o){GL33C.glUniform4fv(l,Arrays.copyOfRange(a,o,o+n*4));}
    public static void glUniformMatrix4fv(int l,int n,boolean t,float[] a,int o){GL33C.glUniformMatrix4fv(l,t,o==0&&a.length==n*16?a:Arrays.copyOfRange(a,o,o+n*16));}
    public static void texImage2D(int target,int level,int format,int w,int h,int border,int pixelFormat,int type,ByteBuffer b){GL33C.glTexImage2D(target,level,format,w,h,border,pixelFormat,type,b);}
    public static String extensions(){StringBuilder s=new StringBuilder();int n=GL33C.glGetInteger(GL_NUM_EXTENSIONS);for(int i=0;i<n;i++)s.append(GL33C.glGetStringi(GL_EXTENSIONS,i)).append(' ');return s.toString();}
    public static String desktopShader(String src){return src.replace("#version 300 es","#version 330 core").replaceAll("(?m)^\\s*precision\\s+\\w+\\s+\\w+\\s*;\\s*$","").replaceAll("\\b(highp|mediump|lowp)\\s+","");}
}