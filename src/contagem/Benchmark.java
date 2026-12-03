package contagem;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Benchmark {

    private static final String[] LIVROS = {"Dracula-165307.txt", "MobyDick-217452.txt", "DonQuixote-388208.txt"};
    private static final int[] COMBINADOS = {5, 20};
    private static final String[] PALAVRAS = {"the", "love"};
    private static final int[] THREADS = {1, 2, 4, 8, 12};
    private static final int EXECUCOES = 5;

    private PrintWriter csv;

    public void executar() throws Exception {
        List<Texto> livros = new ArrayList<>();
        for (String livro : LIVROS) {
            livros.add(new Texto(Path.of("amostras", livro)));
        }
        List<Texto> textos = new ArrayList<>(livros);
        for (int r : COMBINADOS) {
            textos.add(Texto.combinar("Combinado_x" + r, livros, r));
        }

        List<ParallelCPU> pools = new ArrayList<>();
        for (int n : THREADS) {
            pools.add(new ParallelCPU(n));
        }
        ParallelGPU gpu = new ParallelGPU();
        System.out.println("GPU: " + gpu.getNomeDispositivo());

        Files.createDirectories(Path.of("resultados"));
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(
                Path.of("resultados", "resultados.csv"), StandardCharsets.UTF_8))) {
            csv = w;
            csv.println("metodo,threads,arquivo,tamanho_caracteres,palavra,execucao,ocorrencias,tempo_ms,tempo_kernel_ms");

            for (Texto t : textos) {
                for (String palavra : PALAVRAS) {
                    medir(t, palavra, pools, gpu);
                }
            }
        } finally {
            for (ParallelCPU p : pools) {
                p.fechar();
            }
            gpu.fechar();
        }
        System.out.println("CSV gravado em resultados/resultados.csv");
    }

    private void medir(Texto t, String palavra, List<ParallelCPU> pools, ParallelGPU gpu) throws Exception {
        char[] alvoChars = palavra.toCharArray();
        byte[] alvoBytes = Texto.codificar(alvoChars);
        System.out.printf("%-24s \"%s\"%n", t.nome, palavra);

        SerialCPU.contarPalavras(t.chars, 0, t.chars.length, alvoChars);
        for (ParallelCPU p : pools) {
            p.contar(t.chars, alvoChars);
        }
        gpu.contar(t.bytes, alvoBytes);

        for (int exec = 1; exec <= EXECUCOES; exec++) {
            long inicio = System.nanoTime();
            int esperado = SerialCPU.contarPalavras(t.chars, 0, t.chars.length, alvoChars);
            gravar("SerialCPU", 1, t, palavra, exec, esperado, ms(inicio), "");

            for (ParallelCPU p : pools) {
                inicio = System.nanoTime();
                int n = p.contar(t.chars, alvoChars);
                gravar("ParallelCPU", p.getNThreads(), t, palavra, exec, n, ms(inicio), "");
                conferir(n, esperado, "ParallelCPU " + p.getNThreads());
            }

            inicio = System.nanoTime();
            int n = gpu.contar(t.bytes, alvoBytes);
            double tempo = ms(inicio);
            gravar("ParallelGPU", 0, t, palavra, exec, n, tempo,
                    String.format(Locale.ROOT, "%.4f", gpu.getUltimoTempoKernelMs()));
            conferir(n, esperado, "ParallelGPU");
        }
    }

    private void gravar(String metodo, int threads, Texto t, String palavra, int exec,
                        int ocorrencias, double ms, String kernel) {
        csv.printf(Locale.ROOT, "%s,%d,%s,%d,%s,%d,%d,%.4f,%s%n",
                metodo, threads, t.nome, t.chars.length, palavra, exec, ocorrencias, ms, kernel);
    }

    private static void conferir(int obtido, int esperado, String metodo) {
        if (obtido != esperado) {
            System.out.printf("  AVISO: %s contou %d, mas o serial contou %d%n", metodo, obtido, esperado);
        }
    }

    private static double ms(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000.0;
    }
}