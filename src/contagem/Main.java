package contagem;

import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws Exception {
        Texto t = new Texto(Path.of("amostras/Dracula-165307.txt"));
        System.out.println(t.nome);
        System.out.println(t.chars.length);
        System.out.println(new String(t.chars, 0, 40));

        char[] alvo = "love".toCharArray();
        int n = SerialCPU.contarPalavras(t.chars, 0, t.chars.length, alvo);
        System.out.println("SerialCPU: " + n + " ocorrências");
    }
}