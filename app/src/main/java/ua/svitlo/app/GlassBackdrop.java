package ua.svitlo.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Low-cost frosted background: static soft color fields, with GPU blur on supported devices. */
final class GlassBackdrop extends View {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final LampoTheme theme;
 GlassBackdrop(Context c,LampoTheme theme){super(c);this.theme=theme;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);setClickable(false);if(android.os.Build.VERSION.SDK_INT>=31)setRenderEffect(RenderEffect.createBlurEffect(theme.dp(18),theme.dp(18),Shader.TileMode.CLAMP));}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;c.drawColor(theme.light()?0xffe5eaf0:0xff08121e);orb(c,w*.12f,h*.20f,w*.85f,theme.light()?0x9291bfe5:0x99406d94);orb(c,w*.94f,h*.73f,w*.85f,theme.light()?0x80ffd46a:0x806f561c);orb(c,w*.65f,h*.06f,w*.55f,theme.light()?0x90ffffff:0x70304d70);}
 private void orb(Canvas c,float x,float y,float r,int color){paint.setShader(new RadialGradient(x,y,r,new int[]{color,color&0x00ffffff},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r,paint);paint.setShader(null);}
}
