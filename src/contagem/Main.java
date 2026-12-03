package contagem;

import java.nio.file.Path;

public class Main {

    static boolean ehLetraByte(byte b) {
        int v = b & 0xFF;
        return (v >= 'a' && v <= 'z') || (v >= '0' && v <= '9') || v >= 128;
    }

    public static void main(String[] args) throws Exception {
        String[] livros = {"Dracula-165307.txt", "MobyDick-217452.txt", "DonQuixote-388208.txt"};

        for (String livro : livros) {
            Texto t = new Texto(Path.of("amostras", livro));

            int erros = 0;
            for (int i = 0; i < t.chars.length; i++) {
                if (Texto.ehLetra(t.chars[i]) != ehLetraByte(t.bytes[i])) {
                    erros++;
                }
            }
            System.out.printf("%-24s chars=%d bytes=%d divergências=%d%n",
                    livro, t.chars.length, t.bytes.length, erros);
        }

        Texto dq = new Texto(Path.of("amostras", "DonQuixote-388208.txt"));
        String trecho = new String(dq.chars);
        int pos = trecho.indexOf("señor");
        for (int i = pos; i < pos + 5; i++) {
            System.out.printf("'%c' → %d%n", dq.chars[i], dq.bytes[i] & 0xFF);
        }
    }
}