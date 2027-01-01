package br.celular;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

public class TelaCelular extends Screen {
    private static final int LARGURA = 160, ALTURA = 220, POR_PAGINA = 5;
    private final List<String> contatos = Contatos.carregar();
    private String aviso = "";
    private int pagina = 0;
    private EditBox campo;

    public TelaCelular() {
        super(Component.literal("Celular"));
    }

    @Override
    protected void init() {
        int x = (width - LARGURA) / 2, y = (height - ALTURA) / 2;

        campo = new EditBox(font, x + 10, y + 26, 100, 18, Component.literal("Nick"));
        campo.setMaxLength(16);
        addRenderableWidget(campo);
        botao("Add", x + 115, y + 25, 35, this::adicionar);

        int inicio = pagina * POR_PAGINA;
        for (int i = inicio; i < Math.min(inicio + POR_PAGINA, contatos.size()); i++) {
            String nick = contatos.get(i);
            int linha = y + 52 + (i - inicio) * 24;
            botao("Ligar: " + nick, x + 10, linha, 115,
                    () -> aviso = "Chamadas ainda não disponíveis");
            botao("X", x + 130, linha, 20, () -> remover(nick));
        }

        if (pagina > 0) botao("<", x + 10, y + 190, 20, () -> mudarPagina(-1));
        if (inicio + POR_PAGINA < contatos.size()) botao(">", x + 130, y + 190, 20, () -> mudarPagina(1));
        botao("Fechar", x + 50, y + 190, 60, this::onClose);
    }

    private void botao(String texto, int x, int y, int largura, Runnable acao) {
        addRenderableWidget(Button.builder(Component.literal(texto), b -> acao.run())
                .bounds(x, y, largura, 20).build());
    }

    private void adicionar() {
        String nick = campo.getValue().trim();
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) {
            aviso = "Nick inválido";
        } else if (contatos.stream().anyMatch(nick::equalsIgnoreCase)) {
            aviso = "Contato já existe";
        } else {
            contatos.add(nick);
            Contatos.salvar(contatos);
            aviso = "";
            rebuildWidgets();
        }
    }

    private void remover(String nick) {
        contatos.remove(nick);
        Contatos.salvar(contatos);
        if (pagina > 0 && pagina * POR_PAGINA >= contatos.size()) pagina--;
        rebuildWidgets();
    }

    private void mudarPagina(int passo) {
        pagina += passo;
        rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = (width - LARGURA) / 2, y = (height - ALTURA) / 2;
        g.fill(x - 4, y - 4, x + LARGURA + 4, y + ALTURA + 4, 0xFF111111); // borda
        g.fill(x, y, x + LARGURA, y + ALTURA, 0xFF1E2A38);                 // tela
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, "Meus contatos", width / 2, y + 10, 0xFFFFFFFF);
        g.drawCenteredString(font, aviso, width / 2, y + 176, 0xFFFFCC55);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
