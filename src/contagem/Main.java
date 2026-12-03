package contagem;

import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws Exception {
        Texto t = new Texto(Path.of("amostras/Dracula-165307.txt"));
        char[] alvo = "love".toCharArray();

        int[] configuracoes = {1, 2, 4, 7, 8, 12};

        for (int n : configuracoes) {
            ParallelCPU cpu = new ParallelCPU(n);


            for (int i = 0; i < 5; i++) {
                cpu.contar(t.chars, alvo);
            }

            long inicio = System.nanoTime();
            int total = cpu.contar(t.chars, alvo);
            double ms = (System.nanoTime() - inicio) / 1_000_000.0;

            System.out.printf("ParallelCPU (%2d threads): %d ocorrências em %.2f ms%n", n, total, ms);
            cpu.fechar();
        }
    }
}