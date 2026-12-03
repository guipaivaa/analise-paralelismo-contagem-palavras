package contagem;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ParallelCPU {

    private final int nThreads;
    private final ExecutorService pool;

    public ParallelCPU(int nThreads) {
        this.nThreads = nThreads;
        this.pool = Executors.newFixedThreadPool(nThreads);
    }

    public int contar(char[] t, char[] alvo) throws Exception {

        int[] limites = new int[nThreads + 1];
        limites[nThreads] = t.length;

        for (int k = 1; k < nThreads; k++) {
            int corte = (int) ((long) t.length * k / nThreads);
            corte = Math.max(corte, limites[k - 1]);

            while (corte < t.length && Texto.ehLetra(t[corte - 1]) && Texto.ehLetra(t[corte])) {
                corte++;
            }
            limites[k] = corte;
        }

        List<Future<Integer>> partes = new ArrayList<>();
        for (int k = 0; k < nThreads; k++) {
            int de = limites[k];
            int ate = limites[k + 1];
            partes.add(pool.submit(() -> SerialCPU.contarPalavras(t, de, ate, alvo)));
        }

        int total = 0;
        for (Future<Integer> f : partes) {
            total += f.get();
        }
        return total;
    }

    public int getNThreads() {
        return nThreads;
    }

    public void fechar() {
        pool.shutdown();
    }
}