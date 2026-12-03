package contagem;

import java.nio.file.Path;

public class Main {

    private static final int AQUECIMENTO = 3;

    public static void main(String[] args) throws Exception {
        if (args.length >= 2) {
            contar(Path.of(args[0]), args[1]);
        } else {
            new Benchmark().executar();
        }
    }

    private static void contar(Path arquivo, String palavra) throws Exception {
        Texto t = new Texto(arquivo);
        char[] alvoChars = palavra.toLowerCase().toCharArray();
        byte[] alvoBytes = Texto.codificar(alvoChars);
        int nThreads = Runtime.getRuntime().availableProcessors();

        System.out.printf("Arquivo: %s (%d caracteres) | palavra: \"%s\"%n%n", t.nome, t.chars.length, palavra);

        for (int i = 0; i < AQUECIMENTO; i++) {
            SerialCPU.contarPalavras(t.chars, 0, t.chars.length, alvoChars);
        }
        long inicio = System.nanoTime();
        int n = SerialCPU.contarPalavras(t.chars, 0, t.chars.length, alvoChars);
        System.out.printf("SerialCPU: %d ocorrências em %.2f ms%n", n, ms(inicio));

        ParallelCPU cpu = new ParallelCPU(nThreads);
        for (int i = 0; i < AQUECIMENTO; i++) {
            cpu.contar(t.chars, alvoChars);
        }
        inicio = System.nanoTime();
        n = cpu.contar(t.chars, alvoChars);
        System.out.printf("ParallelCPU: %d ocorrências em %.2f ms (%d threads)%n", n, ms(inicio), nThreads);
        cpu.fechar();

        inicio = System.nanoTime();
        ParallelGPU gpu = new ParallelGPU();
        double inicializacao = ms(inicio);
        for (int i = 0; i < AQUECIMENTO; i++) {
            gpu.contar(t.bytes, alvoBytes);
        }
        inicio = System.nanoTime();
        n = gpu.contar(t.bytes, alvoBytes);
        System.out.printf("ParallelGPU: %d ocorrências em %.2f ms (kernel: %.2f ms)%n",
                n, ms(inicio), gpu.getUltimoTempoKernelMs());
        System.out.printf("%nGPU: %s | inicialização do OpenCL (uma vez): %.1f ms%n",
                gpu.getNomeDispositivo(), inicializacao);
        gpu.fechar();
    }

    private static double ms(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000.0;
    }
}
