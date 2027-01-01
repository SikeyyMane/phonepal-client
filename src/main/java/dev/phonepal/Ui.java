package dev.phonepal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class Ui {
    static final int BG=0xff17151f, PANEL=0xff211e2c, CARD=0xff2b2738, LINE=0xff423a51;
    static final int TEXT=0xfff5f0ff, MUTED=0xffb8aec8, ACCENT=0xffb58aff, GREEN=0xff75dba9;
    static void round(GuiGraphics g,int x,int y,int w,int h,int radius,int color) {
        if(w<=0 || h<=0) return;
        int r=Math.min(radius,Math.min(w,h)/2);
        for(int i=0;i<h;i++) {
            int d=Math.min(i,h-1-i);
            int inset=0;
            if(d<r) {
                double dy=r-d-0.5;
                inset=(int)Math.ceil(r-Math.sqrt(Math.max(0,r*r-dy*dy)));
            }
            g.fill(x+inset,y+i,x+w-inset,y+i+1,color);
        }
    }
    static void text(GuiGraphics g,String s,int x,int y,int color) {
        g.drawString(Minecraft.getInstance().font,s,x,y,color,false);
    }
    static String fit(String s,int width) {
        var font=Minecraft.getInstance().font;
        return font.width(s)<=width?s:font.plainSubstrByWidth(s,Math.max(0,width-8))+"...";
    }
    static void icon(GuiGraphics g,String name,int x,int y,int size,int color) {
        String[] a=switch(name) {
            case "Home" -> new String[]{".....##.....","....####....","...##..##...","..##....##..",".##......##.","##..####..##","....#..#....","....#..#....","....#..#....","....####...."};
            case "DMs" -> new String[]{"..########..",".##......##.","##........##","#..######..#","#..........#","#..####....#","##........##",".######.##..","......##....","......#....."};
            case "Requests" -> new String[]{"....####....","...#....#...","...#....#...","....####....","............","..###..###..",".##......##.","##........##","##........##","############"};
            case "Settings" -> new String[]{"....####....","..##....##..",".##..##..##.",".#..#..#..#.","##..#..#..##","##..#..#..##",".#..#..#..#.",".##..##..##.","..##....##..","....####...."};
            case "brand" -> new String[]{"..####......",".#....#.....",".#....#.####","..####.#...#",".......####.","..######....",".#......#...","#........#..","#........#..","############"};
            default -> new String[]{"#..........#",".#........#.","..#......#..","...#....#...","....#..#....","....#..#....","...#....#...","..#......#..",".#........#.","#..........#"};
        };
        for(int r=0;r<a.length;r++) for(int c=0;c<a[r].length();c++) if(a[r].charAt(c)=='#')
            g.fill(x+c*size/12,y+r*size/10,x+(c+1)*size/12,y+(r+1)*size/10,color);
    }
    static final class Action extends Button {
        final String style, glyph;
        final boolean selected;
        Action(String label,int x,int y,int w,int h,String style,String glyph,boolean selected,Runnable action) {
            super(x,y,w,h,Component.literal(label),b->action.run(),DEFAULT_NARRATION);
            this.style=style; this.glyph=glyph; this.selected=selected;
        }
        @Override protected void renderContents(GuiGraphics g,int mx,int my,float delta) {
            int x=getX(), y=getY(), w=getWidth(), h=getHeight();
            boolean hover=isHoveredOrFocused();
            if(style.equals("nav")) {
                if(selected || hover) round(g,x+2,y+1,w-4,h-2,9,selected?0xff49345f:LINE);
                icon(g,glyph,x+w/2-8,y+4,16,selected?ACCENT:MUTED);
                var font=Minecraft.getInstance().font; String s=getMessage().getString();
                text(g,s,x+(w-font.width(s))/2,y+22,selected?TEXT:MUTED);
                return;
            }
            int bg=style.equals("primary")? (hover?0xffc6a5ff:ACCENT)
                :style.equals("row")?(hover?LINE:CARD):(hover?LINE:PANEL);
            round(g,x,y,w,h,Math.min(10,h/2),bg);
            if(style.equals("row")) return;
            String s=getMessage().getString();
            var font=Minecraft.getInstance().font;
            text(g,s,x+(w-font.width(s))/2,y+(h-8)/2,style.equals("primary")?BG:TEXT);
        }
    }
}
