package dev.phonepal;

import com.google.gson.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

public final class PhoneScreen extends Screen {
    private final Screen parent;
    private final SocialConnection social=PhonePalClient.social;
    private int tab, page, x,y,w,h, capacity;
    private String selected="", draft="", friendDraft="", addressDraft="", elyDraft="";
    private boolean hide, invisible, dnd;
    private JsonObject previous;
    private final List<HeadRow> heads=new ArrayList<>();
    private record HeadRow(String name,String ely,int x,int y,int size) {}
    private static final int BG=0xff171923,CARD=0xff282b39,ACCENT=0xffb083ff,TEXT=0xfff5f1ff,MUTED=0xffb8b6c9;
    public PhoneScreen(Screen parent) {
        super(Component.literal("PhonePal")); this.parent=parent;
        addressDraft=social.address;
    }
    private JsonArray array(String key) {
        JsonArray a=social.data.getAsJsonArray(key); return a==null ? new JsonArray() : a;
    }
    private String str(JsonObject o,String key) {
        return o!=null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }
    private JsonObject friend(String id) {
        for(JsonElement e:array("friends")) if(str(e.getAsJsonObject(),"id").equals(id)) return e.getAsJsonObject();
        return new JsonObject();
    }
    private void btn(String s,int bx,int by,int bw,Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(s),b->action.run()).bounds(bx,by,bw,20).build());
    }
    private EditBox field(String hint,String value,int bx,int by,int bw,int max,java.util.function.Consumer<String> update) {
        EditBox f=new EditBox(font,bx,by,bw,20,Component.literal(hint));
        f.setMaxLength(max); f.setValue(value); f.setHint(Component.literal(hint)); f.setResponder(update);
        addRenderableWidget(f); return f;
    }
    private void change(int t) {
        tab=t; page=0; selected=""; draft="";
        if(t==3 && social.data.has("settings")) {
            JsonObject s=social.data.getAsJsonObject("settings");
            elyDraft=str(s,"ely"); hide=s.get("hideIp").getAsBoolean();
            invisible=s.get("invisible").getAsBoolean(); dnd=s.get("dnd").getAsBoolean();
        }
        rebuildWidgets();
    }
    private void row(String name,String ely,int top,Runnable action) {
        btn("",x+12,top,w-24,action);
        heads.add(new HeadRow(name,ely,x+18,top+2,16));
    }
    @Override protected void init() {
        heads.clear();
        w=Math.min(330,width-12); h=Math.min(360,height-10);
        x=(width-w)/2; y=(height-h)/2; capacity=Math.max(1,(h-132)/25);
        btn("X",x+w-27,y+5,20,this::onClose);
        String[] tabs={"Home","DMs","Requests","Settings"};
        int bw=(w-20)/4;
        for(int i=0;i<4;i++) { final int t=i; btn(tabs[i],x+8+i*bw,y+h-27,bw-2,()->change(t)); }
        if(tab==0 || (tab==1 && selected.isEmpty())) {
            JsonArray friends=array("friends");
            int maxPage=Math.max(0,(friends.size()-1)/capacity); page=Math.min(page,maxPage);
            for(int i=page*capacity, r=0;i<friends.size() && r<capacity;i++,r++) {
                JsonObject f=friends.get(i).getAsJsonObject(); String id=str(f,"id");
                row(str(f,"name"),str(f,"ely"),y+51+r*25,()->{
                    selected=id; tab=1; page=0; draft=""; rebuildWidgets();
                });
            }
            int pY=y+h-76;
            if(friends.size()>capacity) {
                btn("<",x+12,pY,24,()->{page=Math.max(0,page-1);rebuildWidgets();});
                btn(">",x+w-36,pY,24,()->{page=Math.min(maxPage,page+1);rebuildWidgets();});
            }
            if(tab==0) {
                field("Player name",friendDraft,x+12,y+h-51,w-89,16,v->friendDraft=v);
                btn("Add",x+w-72,y+h-51,60,()->social.send("type","request","to",friendDraft.trim()));
            }
        } else if(tab==1) {
            btn("Back",x+12,y+39,45,()->{selected="";draft="";rebuildWidgets();});
            String ip=str(friend(selected),"ip");
            if(!ip.isEmpty()) {
                btn("Copy IP",x+12,y+62,70,()->GLFW.glfwSetClipboardString(minecraft.getWindow().handle(),ip));
                if(minecraft.level==null && ServerAddress.isValidAddress(ip))
                    btn("Join server",x+86,y+62,85,()->ConnectScreen.startConnecting(this,minecraft,
                        ServerAddress.parseString(ip),new ServerData("PhonePal",ip,ServerData.Type.OTHER),false,null));
            }
            field("Message",draft,x+12,y+h-51,w-89,200,v->draft=v);
            btn("Send",x+w-72,y+h-51,60,()->{
                if(!draft.isBlank() && social.connected) {
                    social.send("type","message","to",selected,"body",draft); draft=""; rebuildWidgets();
                }
            });
        } else if(tab==2) {
            JsonArray req=array("requests");
            int count=Math.max(1,(h-100)/26), max=Math.max(0,(req.size()-1)/count);
            page=Math.min(page,max);
            for(int i=page*count,r=0;i<req.size() && r<count;i++,r++) {
                String n=req.get(i).getAsString(); int top=y+48+r*26;
                btn("Accept",x+w-112,top,50,()->social.send("type","accept","to",n));
                btn("No",x+w-57,top,40,()->social.send("type","decline","to",n));
            }
            if(req.size()>count) {
                btn("<",x+12,y+h-51,25,()->{page=Math.max(0,page-1);rebuildWidgets();});
                btn(">",x+w-37,y+h-51,25,()->{page=Math.min(max,page+1);rebuildWidgets();});
            }
        } else if(tab==3) {
            field("Worker HTTPS address",addressDraft,x+12,y+47,w-24,250,v->addressDraft=v);
            btn("Connect",x+12,y+70,w-24,()->{social.setAddress(addressDraft);});
            field("Ely.by username (optional)",elyDraft,x+12,y+99,w-24,16,v->elyDraft=v);
            btn("Hide server IP: "+(hide?"On":"Off"),x+12,y+124,w-24,()->{hide=!hide;rebuildWidgets();});
            btn("Appear offline: "+(invisible?"On":"Off"),x+12,y+147,w-24,()->{invisible=!invisible;rebuildWidgets();});
            btn("Do not disturb: "+(dnd?"On":"Off"),x+12,y+170,w-24,()->{dnd=!dnd;rebuildWidgets();});
            btn("Save preferences",x+12,y+193,w-24,()->social.settings(elyDraft,hide,invisible,dnd));
        }
    }
    @Override public void tick() {
        super.tick();
        if(previous!=social.data) {
            boolean first=previous==null || !previous.has("settings");
            previous=social.data;
            if(tab!=3) rebuildWidgets();
            else if(first && social.data.has("settings")) {
                JsonObject s=social.data.getAsJsonObject("settings");
                elyDraft=str(s,"ely"); hide=s.get("hideIp").getAsBoolean();
                invisible=s.get("invisible").getAsBoolean(); dnd=s.get("dnd").getAsBoolean();
                rebuildWidgets();
            }
        }
    }

    private void text(GuiGraphics g,String s,int tx,int ty,int c) {g.drawString(font,s,tx,ty,c,false);}
    private String fit(String s,int max) { return font.width(s)<=max ? s : font.plainSubstrByWidth(s,Math.max(0,max-8))+"…"; }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        g.fill(0,0,width,height,0x99000000); g.fill(x,y,x+w,y+h,BG);
        g.fill(x+3,y+3,x+w-3,y+4,ACCENT);
        text(g,"PhonePal",x+12,y+9,TEXT);
        String status=social.connected?"Connected":social.connecting?"Connecting":"Disconnected";
        text(g,status,x+12,y+25,social.connected?0xff77d9a2:MUTED);
        g.fill(x+10,y+h-33,x+w-10,y+h-32,ACCENT);
        if(tab==0 || (tab==1 && selected.isEmpty())) {
            text(g,tab==0?"Friends":"Conversations",x+12,y+38,TEXT);
            JsonArray fs=array("friends");
            if(fs.isEmpty()) text(g,"No friends yet.",x+14,y+57,MUTED);
            for(int i=page*capacity,r=0;i<fs.size() && r<capacity;i++,r++) {
                JsonObject f=fs.get(i).getAsJsonObject(); String state=str(f,"status");
                String label=switch(state) {case "world" -> "In a world"; case "server" -> "On a server"; case "online" -> "Online"; default -> "Offline";};
                String ip=str(f,"ip"); if(!ip.isEmpty()) label+=" · "+ip;
                text(g,fit(str(f,"name")+" · "+label,w-61),x+42,y+57+r*25,TEXT);
            }
        } else if(tab==1) {
            JsonObject f=friend(selected);
            text(g,fit(str(f,"name"),w-90),x+65,y+45,TEXT);
            JsonObject chats=social.data.getAsJsonObject("chats");
            JsonArray msgs=chats!=null?chats.getAsJsonArray(selected):null;
            if(msgs!=null) {
                int top=str(f,"ip").isEmpty()?65:89; int count=Math.max(1,(h-top-63)/14);
                for(int i=Math.max(0,msgs.size()-count),r=0;i<msgs.size();i++,r++) {
                    JsonObject m=msgs.get(i).getAsJsonObject();
                    String who=str(m,"from").equals(selected)?str(f,"name"):"You";
                    text(g,fit(who+": "+str(m,"body"),w-28),x+14,y+top+r*14,MUTED);
                }
            }
        } else if(tab==2) {
            text(g,"Friend requests",x+12,y+38,TEXT);
            JsonArray rs=array("requests"); int count=Math.max(1,(h-100)/26);
            if(rs.isEmpty()) text(g,"No pending requests.",x+14,y+57,MUTED);
            for(int i=page*count,r=0;i<rs.size() && r<count;i++,r++)
                text(g,fit(rs.get(i).getAsString(),w-135),x+14,y+54+r*26,TEXT);
        } else {
            text(g,"Server and profile",x+12,y+37,TEXT);
            text(g,"Ely.by username (optional)",x+12,y+90,MUTED);
        }
        if(!social.error.isEmpty() && tab!=3) text(g,fit(social.error,w-28),x+14,y+h-90,0xffffa3a3);
        // Draw widgets before row labels so the labels remain visible.
        super.render(g,mx,my,delta);
        for(HeadRow head:heads) {
            Heads.draw(g,head.name,head.ely,head.x,head.y,head.size);
            if(tab==0 || tab==1) {
                JsonObject f=friend(head.name.toLowerCase(Locale.ROOT));
                String st=str(f,"status");
                String label=switch(st) {case "world" -> "In a world"; case "server" -> "On a server"; case "online" -> "Online"; default -> "Offline";};
                String ip=str(f,"ip"); if(!ip.isEmpty()) label+=" · "+ip;
                text(g,fit(head.name+" · "+label,w-61),head.x+24,head.y+5,TEXT);
            }
        }
    }
    @Override public void onClose() { if(minecraft!=null) minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
