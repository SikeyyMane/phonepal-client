package dev.phonepal;

import com.google.gson.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class PhoneScreen extends Screen {
    private final Screen parent;
    private final SocialConnection social=PhonePalClient.social;
    private int tab,page,settingsPage,x,y,w,h,capacity;
    private String selected="",draft="",friendDraft="",addressDraft="",elyDraft="";
    private boolean hide,invisible,dnd;
    private JsonObject previous;
    private final List<Box> boxes=new ArrayList<>();
    private final List<Row> rows=new ArrayList<>();
    private record Box(int x,int y,int w,int h) {}
    private record Row(JsonObject data,int x,int y) {}
    public PhoneScreen(Screen parent) {
        super(Component.literal("PhonePal")); this.parent=parent; addressDraft=social.address;
    }
    private String str(JsonObject o,String k) {return o!=null && o.has(k) && !o.get(k).isJsonNull()?o.get(k).getAsString():"";}
    private JsonArray array(String k) {JsonArray a=social.data.getAsJsonArray(k); return a==null?new JsonArray():a;}
    private JsonObject friend(String id) {
        for(JsonElement e:array("friends")) if(str(e.getAsJsonObject(),"id").equals(id)) return e.getAsJsonObject();
        return new JsonObject();
    }
    private void button(String label,int bx,int by,int bw,int bh,String style,Runnable action) {
        addRenderableWidget(new Ui.Action(label,bx,by,bw,bh,style,"",false,action));
    }
    private void field(String hint,String value,int bx,int by,int bw,int max,java.util.function.Consumer<String> update) {
        boxes.add(new Box(bx,by,bw,24));
        EditBox f=new EditBox(font,bx+8,by+2,bw-16,20,Component.literal(hint));
        f.setBordered(false); f.setMaxLength(max); f.setValue(value); f.setHint(Component.literal(hint)); f.setResponder(update);
        addRenderableWidget(f);
    }
    private void loadSettings() {
        if(social.data.has("settings")) {
            JsonObject s=social.data.getAsJsonObject("settings");
            elyDraft=str(s,"ely"); hide=s.get("hideIp").getAsBoolean();
            invisible=s.get("invisible").getAsBoolean(); dnd=s.get("dnd").getAsBoolean();
        }
    }
    private void change(int next) {
        tab=next; page=0; selected=""; draft="";
        if(next==3) {settingsPage=0; loadSettings();}
        rebuildWidgets();
    }
    @Override protected void init() {
        boxes.clear(); rows.clear();
        w=Math.min(312,width-14); h=Math.min(420,height-12);
        x=(width-w)/2; y=(height-h)/2;
        capacity=Math.max(1,(h-180)/34);
        button("X",x+w-33,y+10,22,22,"secondary",this::onClose);
        String[] tabs={"Home","DMs","Requests","Settings"};
        int bw=(w-16)/4;
        for(int i=0;i<4;i++) {
            final int t=i;
            addRenderableWidget(new Ui.Action(tabs[i],x+8+i*bw,y+h-39,bw,32,"nav",tabs[i],tab==i,()->change(t)));
        }
        if(tab==0 || (tab==1 && selected.isEmpty())) {
            JsonArray fs=array("friends"); int max=Math.max(0,(fs.size()-1)/capacity); page=Math.min(page,max);
            for(int i=page*capacity,r=0;i<fs.size() && r<capacity;i++,r++) {
                JsonObject f=fs.get(i).getAsJsonObject(); String id=str(f,"id"); int top=y+91+r*34;
                rows.add(new Row(f,x+12,top));
                button("",x+12,top,w-24,30,"row",()->{selected=id;tab=1;page=0;draft="";rebuildWidgets();});
            }
            if(fs.size()>capacity) {
                button("<",x+w-64,y+52,24,20,"secondary",()->{page=Math.max(0,page-1);rebuildWidgets();});
                button(">",x+w-36,y+52,24,20,"secondary",()->{page=Math.min(max,page+1);rebuildWidgets();});
            }
            if(tab==0 && social.connected) {
                field("Player name",friendDraft,x+12,y+h-71,w-76,16,v->friendDraft=v);
                button("Add",x+w-60,y+h-71,48,24,"primary",()->social.send("type","request","to",friendDraft.trim()));
            } else if(!social.connected) {
                button("Connect server",x+32,y+h-71,w-64,26,"primary",()->change(3));
            }
        } else if(tab==1) {
            button("Back",x+12,y+83,46,22,"secondary",()->{selected="";page=0;draft="";rebuildWidgets();});
            String ip=str(friend(selected),"ip");
            if(!ip.isEmpty()) {
                button("Copy IP",x+64,y+83,57,22,"secondary",()->GLFW.glfwSetClipboardString(minecraft.getWindow().handle(),ip));
                if(minecraft.level==null && ServerAddress.isValidAddress(ip))
                    button("Join",x+127,y+83,43,22,"primary",()->ConnectScreen.startConnecting(this,minecraft,
                        ServerAddress.parseString(ip),new ServerData("PhonePal",ip,ServerData.Type.OTHER),false,null));
            }
            int maxChatPage=Math.max(0,(chatLines().size()-1)/chatCapacity());
            if(maxChatPage>0) {
                page=Math.min(page,maxChatPage);
                button("<",x+w-64,y+83,24,22,"secondary",()->{page=Math.min(maxChatPage,page+1);rebuildWidgets();});
                button(">",x+w-36,y+83,24,22,"secondary",()->{page=Math.max(0,page-1);rebuildWidgets();});
            }
            field("Write a message...",draft,x+12,y+h-71,w-76,200,v->draft=v);
            button("Send",x+w-60,y+h-71,48,24,"primary",()->{
                if(!draft.isBlank() && social.connected) {social.send("type","message","to",selected,"body",draft);page=0;draft="";rebuildWidgets();}
            });
        } else if(tab==2) {
            JsonArray rs=array("requests"); int count=Math.max(1,(h-156)/34),max=Math.max(0,(rs.size()-1)/count); page=Math.min(page,max);
            for(int i=page*count,r=0;i<rs.size() && r<count;i++,r++) {
                String n=rs.get(i).getAsString(); int top=y+91+r*34;
                button("Yes",x+w-103,top,40,28,"primary",()->social.send("type","accept","to",n));
                button("No",x+w-57,top,43,28,"secondary",()->social.send("type","decline","to",n));
            }
            if(rs.size()>count) {
                button("<",x+12,y+h-71,24,20,"secondary",()->{page=Math.max(0,page-1);rebuildWidgets();});
                button(">",x+w-36,y+h-71,24,20,"secondary",()->{page=Math.min(max,page+1);rebuildWidgets();});
            }
        } else if(tab==3) {
            String[] sections={"Server","Skin","Privacy"}; int sw=(w-28)/3;
            for(int i=0;i<3;i++) {final int n=i;
                button(sections[i],x+12+i*sw,y+82,sw-3,22,settingsPage==i?"primary":"secondary",()->{settingsPage=n;rebuildWidgets();});}
            if(settingsPage==0) {
                button("Reconnect",x+12,y+144,w-24,26,"primary",()->social.reconnect());
            } else if(settingsPage==1) {
                field("Ely.by username (optional)",elyDraft,x+12,y+114,w-24,16,v->elyDraft=v);
                button("Save skin",x+12,y+144,w-24,26,"primary",()->social.settings(elyDraft,hide,invisible,dnd));
            } else {
                button("Hide server IP: "+(hide?"On":"Off"),x+12,y+102,w-24,20,"secondary",()->{hide=!hide;rebuildWidgets();});
                button("Appear offline: "+(invisible?"On":"Off"),x+12,y+123,w-24,20,"secondary",()->{invisible=!invisible;rebuildWidgets();});
                button("Do not disturb: "+(dnd?"On":"Off"),x+12,y+144,w-24,20,"secondary",()->{dnd=!dnd;rebuildWidgets();});
                button("Save",x+12,y+165,w-24,22,"primary",()->social.settings(elyDraft,hide,invisible,dnd));
            }
        }
    }
    @Override public void tick() {
        super.tick();
        if(previous!=social.data) {
            boolean first=previous==null || !previous.has("settings"); previous=social.data;
            if(tab!=3) rebuildWidgets(); else if(first) {loadSettings();rebuildWidgets();}
        }
    }
    private record ChatLine(String text,boolean mine) {}
    private List<ChatLine> chatLines() {
        List<ChatLine> lines=new ArrayList<>();
        JsonObject chats=social.data.getAsJsonObject("chats");
        JsonArray messages=chats==null?null:chats.getAsJsonArray(selected);
        if(messages==null) return lines;
        for(JsonElement e:messages) {
            JsonObject m=e.getAsJsonObject(); boolean mine=!str(m,"from").equals(selected);
            String rest=str(m,"body");
            while(!rest.isEmpty()) {
                String part=font.plainSubstrByWidth(rest,Math.max(20,w-48));
                if(part.isEmpty()) part=rest.substring(0,1);
                if(part.length()<rest.length()) {
                    int space=part.lastIndexOf(' ');
                    if(space>0) part=part.substring(0,space);
                }
                lines.add(new ChatLine(part,mine));
                rest=rest.substring(part.length()).stripLeading();
            }
        }
        return lines;
    }
    private int chatCapacity() { return Math.max(1,(h-190)/15); }

    private String statusLabel(String s) {
        return switch(s) {case "world"->"In a world";case "server"->"On a server";case "online"->"Online";default->"Offline";};
    }
    private void emptyArt(GuiGraphics g,int cx,int cy) {
        Ui.round(g,cx-34,cy-23,46,40,15,0xff49345f);
        Ui.round(g,cx-28,cy-18,36,30,12,0xff654782);
        Ui.round(g,cx-19,cy-11,12,12,6,Ui.ACCENT);
        Ui.round(g,cx-24,cy+3,23,8,4,Ui.ACCENT);
        Ui.round(g,cx+2,cy-9,31,27,10,Ui.LINE);
        Ui.round(g,cx+9,cy-4,9,9,5,Ui.MUTED);
        Ui.round(g,cx+5,cy+7,17,6,3,Ui.MUTED);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        g.fill(0,0,width,height,0x990d0a16);
        Ui.round(g,x-2,y+3,w+4,h,23,0x66000000);
        Ui.round(g,x,y,w,h,21,Ui.LINE);
        Ui.round(g,x+1,y+1,w-2,h-2,20,Ui.BG);
        Ui.round(g,x+7,y+6,w-14,38,14,0xff342542);
        g.fill(x+20,y+7,x+w-20,y+8,Ui.ACCENT);
        Ui.round(g,x+14,y+12,25,25,8,0xff674592);
        Ui.icon(g,"brand",x+19,y+18,15,Ui.TEXT);
        Ui.text(g,"PhonePal",x+46,y+12,Ui.TEXT);
        Ui.text(g,"SOCIAL",x+46,y+24,Ui.ACCENT);
        String state=social.connected && social.data.has("settings")?"Online":social.connecting || social.connected?"Connecting":"Offline";
        int sw=font.width(state)+19;
        Ui.round(g,x+w-40-sw,y+15,sw,17,8,Ui.PANEL);
        Ui.round(g,x+w-35-sw,y+21,5,5,3,social.connected?Ui.GREEN:Ui.MUTED);
        Ui.text(g,state,x+w-26-sw,y+19,Ui.MUTED);
        String title=tab==0?"Friends":tab==1?(selected.isEmpty()?"Messages":str(friend(selected),"name")):tab==2?"Requests":"Settings";
        Ui.text(g,Ui.fit(title,w-28),x+14,y+53,Ui.TEXT);
        String subtitle=tab==0?"Your social circle":tab==1?"Direct messages":tab==2?"Incoming friend requests":"PhonePal preferences";
        Ui.text(g,subtitle,x+14,y+66,Ui.MUTED);
        g.fill(x+13,y+78,x+w-13,y+79,Ui.LINE);
        Ui.round(g,x+7,y+h-42,w-14,35,13,Ui.PANEL);
        if((tab==0 || (tab==1 && selected.isEmpty())) && array("friends").isEmpty()) {
            int cy=y+94+Math.max(0,(h-192)/3);
            if(h>=270) emptyArt(g,x+w/2,cy); else cy=y+81;
            String a=social.connected?"No friends yet":"Connect your server";
            Ui.text(g,a,x+(w-font.width(a))/2,cy+25,Ui.TEXT);
            String b=social.connected?"Add a player to start chatting.":"Connecting to PhonePal automatically.";
            Ui.text(g,Ui.fit(b,w-26),x+(w-font.width(Ui.fit(b,w-26)))/2,cy+39,Ui.MUTED);
        }
        if(tab==2 && array("requests").isEmpty()) Ui.text(g,"No pending requests.",x+16,y+97,Ui.MUTED);
        if(tab==3 && settingsPage==0) {
                        Ui.text(g,"PhonePal server",x+16,y+115,Ui.TEXT);
            Ui.text(g,"phonepal-server.",x+16,y+126,Ui.MUTED);
            Ui.text(g,"lusiferfusiongamer.workers.dev",x+16,y+136,Ui.MUTED);
            String msg=social.error.isEmpty()?(social.connected && social.data.has("settings")?"Connected to PhonePal.":"Connecting automatically..."):social.error;
            String line=Ui.fit(msg,w-32);
            Ui.text(g,line,x+16,y+179,social.error.isEmpty()?Ui.MUTED:0xffffa9af);
            if(!social.error.isEmpty()) Ui.text(g,"Check the Worker version and address.",x+16,y+192,Ui.MUTED);
        }
        if(tab==1 && !selected.isEmpty()) {
            List<ChatLine> lines=chatLines(); int count=chatCapacity();
            int end=Math.max(0,lines.size()-page*count), start=Math.max(0,end-count);
            for(int i=start,r=0;i<end;i++,r++) {
                ChatLine line=lines.get(i); int yy=y+112+r*15;
                Ui.round(g,x+14,yy,w-28,14,6,line.mine()?0xff49345f:Ui.CARD);
                Ui.text(g,line.text(),x+21,yy+3,Ui.TEXT);
            }
        }

        for(Box b:boxes) Ui.round(g,b.x,b.y,b.w,b.h,9,Ui.LINE);
        super.render(g,mx,my,delta);
        for(Row row:rows) {
            JsonObject f=row.data; int xx=row.x, yy=row.y;
            Heads.draw(g,str(f,"name"),str(f,"ely"),xx+5,yy+4,22);
            Ui.text(g,Ui.fit(str(f,"name"),w-70),xx+34,yy+3,Ui.TEXT);
            String st=str(f,"status"), label=statusLabel(st), ip=str(f,"ip");
            if(!ip.isEmpty()) label+=" | "+ip;
            Ui.text(g,Ui.fit(label,w-70),xx+34,yy+15,st.equals("offline")?Ui.MUTED:Ui.GREEN);
        }
        if(tab==2) {
            JsonArray rs=array("requests"); int count=Math.max(1,(h-156)/34);
            for(int i=page*count,r=0;i<rs.size() && r<count;i++,r++)
                Ui.text(g,Ui.fit(rs.get(i).getAsString(),w-132),x+16,y+100+r*34,Ui.TEXT);
        }
    }
    @Override public void onClose() {if(minecraft!=null) minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen() {return false;}
}
