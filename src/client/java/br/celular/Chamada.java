package br.celular;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Estado da ligação, conexão com o servidor e vídeo. */
public final class Chamada {
    public enum Estado { LIVRE, CHAMANDO, TOCANDO, EM_LIGACAO }

    private static final int W = 240, H = 135;
    private static final Identifier VIDEO = Identifier.fromNamespaceAndPath("celular", "video");

    public static Estado estado = Estado.LIVRE;
    public static String outro = "";
    public static String aviso = "";

    private static WebSocket ws;
    private static CompletableFuture<?> fila = CompletableFuture.completedFuture(null);
    private static DynamicTexture textura;
    private static boolean temImagem;
    private static int ticks, sessao;

    public static void conectar() {
        sair();
        int minha = sessao;
        Minecraft mc = Minecraft.getInstance();
        Properties p = new Properties();
        p.setProperty("servidor", "ws://localhost:8080");
        p.setProperty("senha", "troque");
        Path cfg = FabricLoader.getInstance().getConfigDir().resolve("celular.properties");
        try {
            if (Files.exists(cfg)) {
                try (Reader r = Files.newBufferedReader(cfg)) { p.load(r); }
            } else {
                try (Writer w = Files.newBufferedWriter(cfg)) { p.store(w, "Celular"); }
            }
            String sala = mc.getCurrentServer() == null ? "local" : mc.getCurrentServer().ip.toLowerCase();
            String entrar = "entrar|" + p.getProperty("senha") + "|" + sala + "|" + mc.getUser().getName();
            HttpClient.newHttpClient().newWebSocketBuilder()
                    .buildAsync(URI.create(p.getProperty("servidor").trim()), new Ouvinte(minha))
                    .whenComplete((socket, erro) -> mc.execute(() -> {
                        if (erro != null) aviso = "Sem conexão com o servidor";
                        else if (minha != sessao) socket.abort();
                        else { ws = socket; aviso = ""; enviar(entrar); }
                    }));
        } catch (Exception e) {
            aviso = "Erro no celular.properties";
        }
    }

    public static void sair() {
        sessao++;
        if (ws != null) ws.abort();
        ws = null;
        fila = CompletableFuture.completedFuture(null);
        encerrar("");
    }

    public static boolean conectado() { return ws != null; }

    private static synchronized void enviar(String texto) {
        WebSocket s = ws;
        if (s != null) fila = fila.handle((a, b) -> null).thenCompose(x -> s.sendText(texto, true));
    }

    public static void ligar(String nick) {
        if (ws == null || estado != Estado.LIVRE) return;
        estado = Estado.CHAMANDO;
        outro = nick;
        aviso = "";
        enviar("ligar|" + nick);
    }

    public static void aceitar() {
        if (estado != Estado.TOCANDO) return;
        estado = Estado.EM_LIGACAO;
        enviar("aceitar|" + outro);
    }

    public static void desligar() {
        enviar((estado == Estado.TOCANDO ? "recusar|" : "desligar|") + outro);
        encerrar("");
    }

    private static void encerrar(String motivo) {
        estado = Estado.LIVRE;
        temImagem = false;
        aviso = motivo;
    }

    private static void receber(String msg) {
        String[] m = msg.split("\\|", 3);
        if (m.length < 2) return;
        String de = m[1];
        switch (m[0]) {
            case "ligando" -> {
                estado = Estado.TOCANDO;
                outro = de;
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) mc.player.displayClientMessage(
                        Component.literal(de + " está ligando! Aperte P"), false);
            }
            case "aceito" -> { if (de.equalsIgnoreCase(outro)) estado = Estado.EM_LIGACAO; }
            case "recusado" -> encerrar(de + " recusou");
            case "desligado" -> encerrar(de + " desligou");
            case "erro" -> encerrar(de);
            case "quadro" -> { if (estado == Estado.EM_LIGACAO && m.length == 3) mostrar(m[2]); }
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (estado == Estado.TOCANDO && ticks % 20 == 0) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f));
        }
        // cerca de 6 quadros por segundo; pula se o envio anterior não terminou
        if (estado == Estado.EM_LIGACAO && ticks % 3 == 0 && fila.isDone()) {
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), img -> {
                BufferedImage pequena = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
                try (img) {
                    for (int y = 0; y < H; y++)
                        for (int x = 0; x < W; x++)
                            pequena.setRGB(x, y, img.getPixel(x * img.getWidth() / W, y * img.getHeight() / H));
                }
                CompletableFuture.runAsync(() -> {
                    try {
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        ImageIO.write(pequena, "jpg", out);
                        enviar("quadro|" + outro + "|" + Base64.getEncoder().encodeToString(out.toByteArray()));
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                });
            });
        }
    }

    private static void mostrar(String base64) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
            if (img == null || img.getWidth() != W || img.getHeight() != H) return;
            if (textura == null) {
                textura = new DynamicTexture(() -> "celular-video", new NativeImage(W, H, false));
                Minecraft.getInstance().getTextureManager().register(VIDEO, textura);
            }
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++)
                    textura.getPixels().setPixel(x, y, 0xFF000000 | img.getRGB(x, y));
            textura.upload();
            temImagem = true;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void desenhar(GuiGraphics g) {
        if (estado != Estado.EM_LIGACAO) return;
        Minecraft mc = Minecraft.getInstance();
        int x = g.guiWidth() - 164, y = 6;
        g.fill(x - 2, y - 2, x + 162, y + 104, 0xFF111111);
        if (temImagem) g.blit(RenderPipelines.GUI_TEXTURED, VIDEO, x, y, 0f, 0f, 160, 90, 160, 90);
        g.drawString(mc.font, "AO VIVO: " + outro, x + 2, y + 93, 0xFFFF5555);
    }

    private static class Ouvinte implements WebSocket.Listener {
        private final int minha;
        private final StringBuilder texto = new StringBuilder();

        Ouvinte(int minha) { this.minha = minha; }

        @Override
        public CompletionStage<?> onText(WebSocket s, CharSequence parte, boolean fim) {
            texto.append(parte);
            if (fim) {
                String msg = texto.toString();
                texto.setLength(0);
                Minecraft.getInstance().execute(() -> { if (minha == sessao) receber(msg); });
            }
            s.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket s, int codigo, String motivo) {
            caiu();
            return null;
        }

        @Override
        public void onError(WebSocket s, Throwable erro) { caiu(); }

        private void caiu() {
            Minecraft.getInstance().execute(() -> {
                if (minha == sessao) { ws = null; encerrar("Conexão perdida"); }
            });
        }
    }
}
