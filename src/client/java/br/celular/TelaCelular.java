package br.celular;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

public class TelaCelular extends Screen {
    private static final int LARGURA = 160, ALTURA = 220, POR_PAGINA = 6;
    private int pagina = 0;
    private Chamada.Estado mostrado;

    public TelaCelular() { super(Component.literal("Celular")); }

    @Override
    protected void init() {
        int x = (width - LARGURA) / 2, y = (height - ALTURA) / 2;
        mostrado = Chamada.estado;

        if (mostrado == Chamada.Estado.TOCANDO) {
            botao("Aceitar", x + 10, y + 120, 65, () -> { Chamada.aceitar(); onClose(); });
            botao("Recusar", x + 85, y + 120, 65, Chamada::desligar);
        } else if (mostrado != Chamada.Estado.LIVRE) {
            botao("Desligar", x + 40, y + 120, 80, Chamada::desligar);
        } else {
            if (!Chamada.conectado()) botao("Reconectar", x + 30, y + 165, 100, Chamada::conectar);
            List<String> online = minecraft.getConnection().getOnlinePlayers().stream()
                    .map(i -> i.getProfile().name())
                    .filter(n -> !n.equalsIgnoreCase(minecraft.getUser().getName()))
                    .sorted(String.CASE_INSENSITIVE_ORDER).toList();
            pagina = Math.min(pagina, Math.max(0, (online.size() - 1) / POR_PAGINA));
            int inicio = pagina * POR_PAGINA;
            for (int i = inicio; i < Math.min(inicio + POR_PAGINA, online.size()); i++) {
                String nick = online.get(i);
                botao("Ligar: " + nick, x + 10, y + 26 + (i - inicio) * 22, 140, () -> Chamada.ligar(nick));
            }
            if (pagina > 0) botao("<", x + 10, y + 192, 20, () -> { pagina--; rebuildWidgets(); });
            if (inicio + POR_PAGINA < online.size())
                botao(">", x + 130, y + 192, 20, () -> { pagina++; rebuildWidgets(); });
        }
        botao("Fechar", x + 50, y + 192, 60, this::onClose);
    }

    private void botao(String texto, int x, int y, int largura, Runnable acao) {
        addRenderableWidget(Button.builder(Component.literal(texto), b -> acao.run())
                .bounds(x, y, largura, 20).build());
    }

    @Override
    public void tick() {
        if (mostrado != Chamada.estado) rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = (width - LARGURA) / 2, y = (height - ALTURA) / 2;
        g.fill(x - 4, y - 4, x + LARGURA + 4, y + ALTURA + 4, 0xFF111111);
        g.fill(x, y, x + LARGURA, y + ALTURA, 0xFF1E2A38);
        super.render(g, mouseX, mouseY, delta);
        String titulo = switch (Chamada.estado) {
            case LIVRE -> "Players online";
            case CHAMANDO -> "Ligando para " + Chamada.outro;
            case TOCANDO -> Chamada.outro + " está ligando";
            case EM_LIGACAO -> "Em chamada: " + Chamada.outro;
        };
        g.drawCenteredString(font, titulo, width / 2, y + 10, 0xFFFFFFFF);
        g.drawCenteredString(font, Chamada.aviso, width / 2, y + 150, 0xFFFFCC55);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
