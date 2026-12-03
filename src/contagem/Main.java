package contagem;

import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws Exception {
        Texto t = new Texto(Path.of("amostras/Dracula-165307.txt"));
        String palavra = "the";
        byte[] alvo = Texto.codificar(palavra.toCharArray());

        ParallelGPU gpu = new ParallelGPU();
        System.out.println("GPU: " + gpu.getNomeDispositivo());

        for (int i = 0; i < 5; i++) {
            gpu.contar(t.bytes, alvo);
        }

        for (int rodada = 1; rodada <= 5; rodada++) {
            long inicio = System.nanoTime();
            int total = gpu.contar(t.bytes, alvo);
            double ms = (System.nanoTime() - inicio) / 1_000_000.0;

            System.out.printf("Rodada %d → ParallelGPU: %d ocorrências em %.2f ms (kernel: %.2f ms)%n",
                    rodada, total, ms, gpu.getUltimoTempoKernelMs());
        }

        int serial = SerialCPU.contarPalavras(t.chars, 0, t.chars.length, palavra.toCharArray());
        System.out.println("SerialCPU (conferência): " + serial);

        gpu.fechar();
    }
}