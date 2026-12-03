package contagem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class Texto {
    public final String nome;
    public final char[] chars;
    public final byte[] bytes;

    public Texto(Path arquivo) throws IOException {
        this.nome = arquivo.getFileName().toString();

        byte[] lidos = Files.readAllBytes(arquivo);
        String conteudo = new String(lidos, StandardCharsets.UTF_8);
        String minusculo = conteudo.toLowerCase(Locale.ROOT);
        this.chars = minusculo.toCharArray();
        this.bytes = codificar(this.chars);
    }

    public static boolean ehLetra(char c) {
        return Character.isLetterOrDigit(c);
    }

    public static byte[] codificar(char[] cs) {
        byte[] b = new byte[cs.length];
        for (int i = 0; i < cs.length; i++) {
            char c = cs[i];
            if (c < 128) {
                b[i] = (byte) c;
            } else if (Character.isLetterOrDigit(c)) {
                b[i] = (byte) (0x80 | (c & 0x7F));
            } else {
                b[i] = (byte) ' ';
            }
        }
        return b;
    }
}