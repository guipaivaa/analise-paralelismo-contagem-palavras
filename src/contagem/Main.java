package contagem;

import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws Exception {
        Texto t = new Texto(Path.of("amostras/Dracula-165307.txt"));
        System.out.println(t.nome);
        System.out.println(t.chars.length);
        System.out.println(new String(t.chars, 0, 40));
    }
}