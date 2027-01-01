package br.celular;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Salva os contatos em config/celular_contatos.txt, um nick por linha. */
public final class Contatos {
    private static final Path ARQUIVO =
            FabricLoader.getInstance().getConfigDir().resolve("celular_contatos.txt");

    public static List<String> carregar() {
        try {
            if (Files.exists(ARQUIVO)) return new ArrayList<>(Files.readAllLines(ARQUIVO));
        } catch (IOException e) {
            e.printStackTrace();
        }
        return new ArrayList<>();
    }

    public static void salvar(List<String> contatos) {
        try {
            Files.write(ARQUIVO, contatos);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
