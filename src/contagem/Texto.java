package contagem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class Texto {
    public final String nome;
    public final char[] chars;

    public Texto(Path arquivo) throws IOException {
        this.nome = arquivo.getFileName().toString();

        byte[] bytes = Files.readAllBytes(arquivo);
        String conteudo = new String(bytes, StandardCharsets.UTF_8);
        String minusculo = conteudo.toLowerCase(Locale.ROOT);
        this.chars = minusculo.toCharArray();
    }

    public static boolean ehLetra(char c) {
        return Character.isLetterOrDigit(c);
    }
}