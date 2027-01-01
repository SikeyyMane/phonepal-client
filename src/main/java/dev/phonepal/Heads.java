package dev.phonepal;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.GuiGraphics;

final class Heads {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6))
        .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final ConcurrentHashMap<String,CompletableFuture<BufferedImage>> CACHE=new ConcurrentHashMap<>();
    private static byte[] get(String url) throws Exception {
        var req=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build();
        var r=HTTP.send(req,HttpResponse.BodyHandlers.ofByteArray());
        if (r.statusCode()!=200 || r.body().length>1048576) throw new Exception("Unavailable");
        return r.body();
    }
    private static BufferedImage load(String name,String ely) {
        try {
            String url;
            if (ely.matches("[A-Za-z0-9_]{3,16}")) url="https://skinsystem.ely.by/skins/"+ely+".png";
            else {
                if (!name.matches("[A-Za-z0-9_]{3,16}")) return null;
                JsonObject profile=JsonParser.parseString(new String(get("https://api.mojang.com/users/profiles/minecraft/"+name),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                String id=profile.get("id").getAsString();
                JsonObject session=JsonParser.parseString(new String(get("https://sessionserver.mojang.com/session/minecraft/profile/"+id),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                String value=session.getAsJsonArray("properties").get(0).getAsJsonObject().get("value").getAsString();
                JsonObject textures=JsonParser.parseString(new String(Base64.getDecoder().decode(value),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                url=textures.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
                if (url.startsWith("http://textures.minecraft.net/")) url="https://"+url.substring(7);
                if (!url.startsWith("https://textures.minecraft.net/")) return null;
            }
            BufferedImage image=ImageIO.read(new ByteArrayInputStream(get(url)));
            return image!=null && image.getWidth()>=64 && image.getHeight()>=32 ? image : null;
        } catch (Exception e) { return null; }
    }
    static void draw(GuiGraphics g,String name,String ely,int x,int y,int size) {
        String k=name+":"+ely;
        if (CACHE.size()>256 && !CACHE.containsKey(k)) CACHE.clear();
        var future=CACHE.computeIfAbsent(k,unused->CompletableFuture.supplyAsync(()->load(name,ely)));
        BufferedImage img=future.getNow(null);
        for (int row=0;row<8;row++) for (int col=0;col<8;col++) {
            int color;
            if (img!=null) {
                int sx=img.getWidth()/64, sy=img.getHeight()/(img.getHeight()>=64?64:32);
                color=img.getRGB((8+col)*sx,(8+row)*sy);
                if (img.getWidth()>=64 && img.getHeight()>=64) {
                    int overlay=img.getRGB((40+col)*sx,(8+row)*sy);
                    if ((overlay>>>24)>127) color=overlay;
                }
                color |= 0xff000000;
            } else {
                String[] steve={"hhhhhhhh","hhhhhhhh","hsssss sh","sse sse s","ssssssss","ssbbbbss","ssbmm bss","sssbbsss"};
                char c=steve[row].charAt(col);
                color=c=='h'?0xff493224:c=='e'?0xff443d82:c=='b'||c=='m'?0xff885d42:0xffb88868;
            }
            g.fill(x+col*size/8,y+row*size/8,x+(col+1)*size/8,y+(row+1)*size/8,color);
        }
    }
}
