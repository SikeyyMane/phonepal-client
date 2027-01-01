package dev.phonepal;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class Notifications {
    private record Notice(String name,String ely,String body) {}
    private static final ArrayDeque<Notice> queue=new ArrayDeque<>();
    private static Notice current;
    private static long started;
    static void add(String name,String ely,String body) {
        if(queue.size()<20) queue.add(new Notice(name,ely,body));
    }
    static void render(GuiGraphics g) {
        Minecraft mc=Minecraft.getInstance();
        long now=System.currentTimeMillis();
        if(current!=null && now-started>4500) current=null;
        if(current==null && !queue.isEmpty()) { current=queue.remove(); started=now; }
        if(current==null) return;
        int width=Math.min(190,mc.getWindow().getGuiScaledWidth()-12);
        int x=mc.getWindow().getGuiScaledWidth()-width-6, y=6;
        g.fill(x,y,x+width,y+34,0xff252635);
        g.fill(x,y,x+2,y+34,0xffb083ff);
        Heads.draw(g,current.name,current.ely,x+6,y+7,20);
        g.drawString(mc.font,fit(mc,current.name,width-38),x+32,y+5,0xfff5f1ff,false);
        g.drawString(mc.font,fit(mc,current.body,width-38),x+32,y+18,0xffb8b6c9,false);
    }
    private static String fit(Minecraft mc,String s,int width) {
        return mc.font.width(s)<=width?s:mc.font.plainSubstrByWidth(s,Math.max(0,width-8))+"…";
    }
}
