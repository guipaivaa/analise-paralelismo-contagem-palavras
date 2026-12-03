package contagem;

import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws Exception {
        Texto t = new Texto(Path.of("amostras/Dracula-165307.txt"));   // fora do cronômetro
        char[] alvo = "the".toCharArray();

        for (int rodada = 1; rodada <= 20; rodada++) {
            long inicio = System.nanoTime();
            int n = SerialCPU.contarPalavras(t.chars, 0, t.chars.length, alvo);
            double ms = (System.nanoTime() - inicio) / 1_000_000.0;

            System.out.printf("Rodada %d → SerialCPU: %d ocorrências em %.2f ms%n", rodada, n, ms);
        }
    }
}