package contagem;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Resumo {

    public static void main(String[] args) throws Exception {
        gerar(Path.of("resultados", "resultados.csv"), Path.of("resultados", "resumo.csv"));
    }

    public static void gerar(Path entrada, Path saida) throws Exception {
        List<String> linhas = Files.readAllLines(entrada, StandardCharsets.UTF_8);

        Map<String, List<String[]>> grupos = new LinkedHashMap<>();
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] c = linha.split(",", -1);
            String chave = c[0] + "," + c[1] + "," + c[2] + "," + c[4];
            grupos.computeIfAbsent(chave, k -> new ArrayList<>()).add(c);
        }

        Map<String, Double> mediaSerial = new HashMap<>();
        for (List<String[]> g : grupos.values()) {
            String[] c = g.get(0);
            if (c[0].equals("SerialCPU")) {
                mediaSerial.put(c[2] + "," + c[4], media(coluna(g, 7)));
            }
        }

        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(saida, StandardCharsets.UTF_8))) {
            w.println("metodo,threads,arquivo,tamanho_caracteres,palavra,ocorrencias,execucoes,"
                    + "media_ms,desvio_ms,min_ms,max_ms,media_kernel_ms,speedup");

            for (List<String[]> g : grupos.values()) {
                String[] c = g.get(0);
                double[] tempos = coluna(g, 7);
                double media = media(tempos);
                double speedup = mediaSerial.get(c[2] + "," + c[4]) / media;
                String kernel = c[8].isEmpty() ? "" : String.format(Locale.ROOT, "%.4f", media(coluna(g, 8)));

                w.printf(Locale.ROOT, "%s,%s,%s,%s,%s,%s,%d,%.4f,%.4f,%.4f,%.4f,%s,%.4f%n",
                        c[0], c[1], c[2], c[3], c[4], c[6], g.size(),
                        media, desvio(tempos), minimo(tempos), maximo(tempos), kernel, speedup);

                if (c[4].equals("the")) {
                    System.out.printf("%-24s %-12s %2s threads  média %8.2f ms  ± %6.2f  speedup %5.2fx%n",
                            c[2], c[0], c[1], media, desvio(tempos), speedup);
                }
            }
        }
        System.out.println("Resumo gravado em " + saida);
    }

    private static double[] coluna(List<String[]> grupo, int indice) {
        double[] v = new double[grupo.size()];
        for (int i = 0; i < v.length; i++) {
            v[i] = Double.parseDouble(grupo.get(i)[indice]);
        }
        return v;
    }

    private static double media(double[] v) {
        double soma = 0;
        for (double x : v) {
            soma += x;
        }
        return soma / v.length;
    }

    private static double desvio(double[] v) {
        if (v.length < 2) {
            return 0;
        }
        double m = media(v);
        double soma = 0;
        for (double x : v) {
            soma += (x - m) * (x - m);
        }
        return Math.sqrt(soma / (v.length - 1));
    }

    private static double minimo(double[] v) {
        return Arrays.stream(v).min().orElse(0);
    }

    private static double maximo(double[] v) {
        return Arrays.stream(v).max().orElse(0);
    }
}