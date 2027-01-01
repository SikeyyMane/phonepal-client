package dev.phonepal;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

final class SocialConnection implements WebSocket.Listener {
    private static final Gson GSON = new Gson();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("phonepal.properties");
    volatile JsonObject data = new JsonObject();
    volatile String error = "", address = "";
    volatile boolean connected, connecting;
    private volatile WebSocket socket;
    private volatile int generation;
    private long nextAttempt, lastSeen = -1;
    private String lastPresence = "";
    private CompletableFuture<WebSocket> queue = CompletableFuture.completedFuture(null);
    SocialConnection() {
        try {
            Properties p = new Properties();
            if (Files.exists(file)) try (var in = Files.newInputStream(file)) { p.load(in); }
            address = p.getProperty("address", "");
        } catch (Exception ignored) {}
    }
    void setAddress(String value) {
        address = value.trim();
        generation++;
        if (socket != null) socket.abort();
        socket = null; connected = false; connecting = false; data = new JsonObject();
        lastSeen = -1; lastPresence = ""; nextAttempt = 0; error = "";
        try {
            Files.createDirectories(file.getParent());
            Properties p = new Properties(); p.setProperty("address",address);
            try (var out = Files.newOutputStream(file)) { p.store(out,"PhonePal"); }
        } catch (Exception e) { error = "Could not save address"; }
    }
    void tick(Minecraft mc) {
        if (address.isBlank()) return;
        long now = System.currentTimeMillis();
        if (!connected && !connecting && now >= nextAttempt) {
            nextAttempt = now + 10000;
            try {
                URI base = URI.create(address);
                if (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost() == null) {
                    error = "Enter the HTTPS Worker address"; return;
                }
                URI uri = URI.create("wss://" + base.getRawAuthority() + "/live");
                int g = ++generation;
                connecting = true;
                http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10)).buildAsync(uri,new WebSocket.Listener() {
                    private final StringBuilder buffer = new StringBuilder();
                    public void onOpen(WebSocket ws) {
                        if (g != generation) { ws.abort(); return; }
                        socket=ws; connected=true; connecting=false; error="";
                        synchronized (SocialConnection.this) { queue=CompletableFuture.completedFuture(ws); }
                        send("type","hello","name",mc.getUser().getName());
                        ws.request(1);
                    }
                    public CompletionStage<?> onText(WebSocket ws, CharSequence text, boolean last) {
                        if (g == generation) {
                            buffer.append(text);
                            if (last) {
                                String message=buffer.toString(); buffer.setLength(0);
                                mc.execute(() -> receive(message,mc));
                            }
                        }
                        ws.request(1); return null;
                    }
                    public CompletionStage<?> onClose(WebSocket ws,int code,String reason) {
                        if (g == generation) disconnected("Connection closed"); return null;
                    }
                    public void onError(WebSocket ws,Throwable t) {
                        if (g == generation) disconnected("Connection failed");
                    }
                }).exceptionally(t -> { if (g == generation) disconnected("Connection failed"); return null; });
            } catch (Exception e) { connecting=false; error="Invalid server address"; }
        }
        if (connected) {
            String status = mc.level == null ? "online" : mc.getCurrentServer() == null ? "world" : "server";
            String ip = status.equals("server") ? mc.getCurrentServer().ip : "";
            String current = status + ":" + ip;
            if (!current.equals(lastPresence)) {
                lastPresence=current;
                send("type","presence","status",status,"ip",ip);
            }
        }
    }
    private void disconnected(String why) {
        connected=false; connecting=false; socket=null; lastPresence=""; error=why;
    }
    synchronized void send(String... fields) {
        if (!connected || socket == null) { error="Not connected"; return; }
        JsonObject obj=new JsonObject();
        for (int i=0;i+1<fields.length;i+=2) obj.addProperty(fields[i],fields[i+1]);
        String json=GSON.toJson(obj);
        WebSocket ws=socket;
        queue=queue.handle((v,e)->ws).thenCompose(v -> ws.sendText(json,true));
        queue.exceptionally(e -> { if (socket == ws) disconnected("Send failed"); return null; });
    }
    void settings(String ely, boolean hide, boolean invisible, boolean dnd) {
        if (!connected || socket == null) return;
        JsonObject o=new JsonObject(); o.addProperty("type","settings"); o.addProperty("ely",ely);
        o.addProperty("hideIp",hide); o.addProperty("invisible",invisible); o.addProperty("dnd",dnd);

        // Settings use JSON booleans on the wire.
        sendJson(o);
    }
    private synchronized void sendJson(JsonObject obj) {
        WebSocket ws=socket;
        if (ws == null || !connected) return;
        String json=GSON.toJson(obj);
        queue=queue.handle((v,e)->ws).thenCompose(v -> ws.sendText(json,true));
        queue.exceptionally(e -> { if (socket == ws) disconnected("Send failed"); return null; });
    }
    private void receive(String text,Minecraft mc) {
        try {
            JsonObject o=JsonParser.parseString(text).getAsJsonObject();
            String type=o.get("type").getAsString();
            if(type.equals("error")) { error=o.get("message").getAsString(); return; }
            if(!type.equals("snapshot")) return;
            String me=o.get("name").getAsString().toLowerCase(java.util.Locale.ROOT);
            Path seenFile=file.resolveSibling("phonepal-seen.properties");
            String seenKey=address+"|"+me;
            Properties seen=new Properties();
            if(lastSeen<0) {
                try {
                    if(Files.exists(seenFile)) try(var in=Files.newInputStream(seenFile)) { seen.load(in); }
                    lastSeen=Long.parseLong(seen.getProperty(seenKey,"0"));
                } catch(Exception ignored) { lastSeen=0; }
            }
            long newest=lastSeen;
            boolean dnd=o.getAsJsonObject("settings").get("dnd").getAsBoolean();
            java.util.TreeMap<Long,String[]> notices=new java.util.TreeMap<>();
            for(var entry:o.getAsJsonObject("chats").entrySet()) {
                String name=entry.getKey(), ely="";
                for(JsonElement f:o.getAsJsonArray("friends")) {
                    JsonObject friend=f.getAsJsonObject();
                    if(friend.get("id").getAsString().equals(entry.getKey())) {
                        name=friend.get("name").getAsString(); ely=friend.get("ely").getAsString(); break;
                    }
                }
                for(JsonElement e:entry.getValue().getAsJsonArray()) {
                    JsonObject m=e.getAsJsonObject(); long id=m.get("id").getAsLong();
                    newest=Math.max(newest,id);
                    if(id>lastSeen && !dnd && !m.get("from").getAsString().equals(me))
                        notices.put(id,new String[]{name,ely,m.get("body").getAsString()});
                }
            }
            while(notices.size()>5) notices.pollFirstEntry();
            for(String[] n:notices.values()) Notifications.add(n[0],n[1],n[2]);
            if(newest!=lastSeen || !Files.exists(seenFile)) {
                lastSeen=newest;
                try {
                    if(Files.exists(seenFile)) try(var in=Files.newInputStream(seenFile)) { seen.load(in); }
                    seen.setProperty(seenKey,Long.toString(newest));
                    Files.createDirectories(seenFile.getParent());
                    try(var out=Files.newOutputStream(seenFile)) { seen.store(out,"PhonePal notification position"); }
                } catch(Exception ignored) {}
            }
            if(!o.equals(data)) data=o;
            error="";
        } catch(Exception ignored) { error="Invalid server response"; }
    }

}