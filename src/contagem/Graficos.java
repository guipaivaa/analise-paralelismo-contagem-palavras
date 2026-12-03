package contagem;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

public final class Graficos {

    private static final Color[] CORES = {
        new Color(0x2a78d6), new Color(0xeb6834), new Color(0x1baf7a), new Color(0xeda100),
        new Color(0xe87ba4), new Color(0x008300), new Color(0x6250d6), new Color(0xe34948),
    };
    private static final Color FUNDO = Color.WHITE;
    private static final Color TEXTO = new Color(0x1f1f1e);
    private static final Color TEXTO_SECUNDARIO = new Color(0x5f5e5a);
    private static final Color GRADE = new Color(0xe6e5e0);
    private static final Color EIXO = new Color(0xb4b2a9);
    private static final Color IDEAL = new Color(0x8a8880);

    private static final NumberFormat NUM = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR"));

    public static void main(String[] args) throws Exception {
        executar(args, System.out);
    }

    public static void executar(String[] args, PrintStream out) throws Exception {
        boolean somentePng = false;
        Path resumo = Path.of("resultados", "resumo.csv");
        Path saida = Path.of("graficos");
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--png" -> somentePng = true;
                case "--resumo" -> resumo = Path.of(args[++i]);
                case "--saida" -> saida = Path.of(args[++i]);
                default -> throw new IllegalArgumentException("Opção desconhecida: " + args[i]);
            }
        }
        if (!Files.exists(resumo)) {
            out.println("Arquivo " + resumo + " não encontrado. Rode primeiro o Benchmark e o Resumo.");
            return;
        }

        List<Grafico> graficos = montar(lerCsv(resumo));
        Path simples = resumo.resolveSibling("resultados_gpu_simples.csv");
        if (Files.exists(simples)) {
            Path resumoSimples = resumo.resolveSibling("resumo_gpu_simples.csv");
            Resumo.gerar(simples, resumoSimples);
            graficos.add(comparacaoGpu(lerCsv(resumo), lerCsv(resumoSimples)));
        }
        Files.createDirectories(saida);
        for (Grafico g : graficos) {
            Path png = saida.resolve(g.arquivo + ".png");
            g.salvarPng(png, 1100, 620);
            out.println("Gráfico salvo: " + png);
        }

        if (!somentePng && !GraphicsEnvironment.isHeadless()) {
            SwingUtilities.invokeLater(() -> abrirJanela(graficos));
        }
    }

    private static List<Map<String, String>> lerCsv(Path arquivo) throws IOException {
        List<String> linhas = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
        String[] cabecalho = linhas.get(0).split(",");
        List<Map<String, String>> dados = new ArrayList<>();
        for (String linha : linhas.subList(1, linhas.size())) {
            if (linha.isBlank()) {
                continue;
            }
            String[] campos = linha.split(",", -1);
            Map<String, String> m = new HashMap<>();
            for (int i = 0; i < cabecalho.length; i++) {
                m.put(cabecalho[i], i < campos.length ? campos[i] : "");
            }
            dados.add(m);
        }
        return dados;
    }

    private static double num(Map<String, String> m, String coluna) {
        String v = m.get(coluna);
        return v == null || v.isEmpty() ? Double.NaN : Double.parseDouble(v);
    }

    private static List<Grafico> montar(List<Map<String, String>> dados) {
        List<Grafico> graficos = new ArrayList<>();
        List<String> palavras = dados.stream().map(m -> m.get("palavra")).distinct().toList();

        for (String palavra : palavras) {
            List<Map<String, String>> d = dados.stream().filter(m -> m.get("palavra").equals(palavra)).toList();

            Map<String, Double> tamanhoMb = new LinkedHashMap<>();
            d.stream().sorted(Comparator.comparingDouble(m -> num(m, "tamanho_caracteres")))
                    .forEach(m -> tamanhoMb.putIfAbsent(m.get("arquivo"), num(m, "tamanho_caracteres") / 1_000_000.0));
            List<String> arquivos = new ArrayList<>(tamanhoMb.keySet());

            int maxThreads = d.stream().filter(m -> m.get("metodo").equals("ParallelCPU"))
                    .mapToInt(m -> (int) num(m, "threads")).max().orElse(0);
            boolean temGpu = d.stream().anyMatch(m -> m.get("metodo").equals("ParallelGPU"));

            List<String> series = new ArrayList<>(List.of("SerialCPU", "ParallelCPU (" + maxThreads + " threads)"));
            if (temGpu) {
                series.add("ParallelGPU");
            }

            double[][] valores = new double[series.size()][arquivos.size()];
            double[][] erros = new double[series.size()][arquivos.size()];
            for (int c = 0; c < arquivos.size(); c++) {
                String arq = arquivos.get(c);
                Map<String, String> s = buscar(d, "SerialCPU", 1, arq);
                Map<String, String> p = buscar(d, "ParallelCPU", maxThreads, arq);
                Map<String, String> gp = buscar(d, "ParallelGPU", 0, arq);
                List<Map<String, String>> linhas = new ArrayList<>();
                linhas.add(s);
                linhas.add(p);
                if (temGpu) {
                    linhas.add(gp);
                }
                for (int i = 0; i < linhas.size(); i++) {
                    valores[i][c] = linhas.get(i) == null ? Double.NaN : num(linhas.get(i), "media_ms");
                    erros[i][c] = linhas.get(i) == null ? 0 : num(linhas.get(i), "desvio_ms");
                }
            }
            List<String> categorias = arquivos.stream()
                    .map(a -> rotulo(a) + "\n" + fmt(tamanhoMb.get(a), 2) + " mi caract.").toList();
            graficos.add(new GraficoBarras("Tempo médio de contagem por arquivo — palavra \"" + palavra + "\"",
                    "tempo_por_arquivo_" + palavra, "Tempo médio (ms) — barra de erro = desvio padrão",
                    categorias, series, valores, erros));

            List<Serie> porTamanho = new ArrayList<>();
            for (int i = 0; i < series.size(); i++) {
                double[][] pts = new double[arquivos.size()][];
                for (int c = 0; c < arquivos.size(); c++) {
                    pts[c] = new double[] {tamanhoMb.get(arquivos.get(c)), valores[i][c]};
                }
                porTamanho.add(new Serie(series.get(i), CORES[i], false, pts));
            }
            if (temGpu) {
                double[][] pts = new double[arquivos.size()][];
                for (int c = 0; c < arquivos.size(); c++) {
                    Map<String, String> gp = buscar(d, "ParallelGPU", 0, arquivos.get(c));
                    pts[c] = new double[] {tamanhoMb.get(arquivos.get(c)), gp == null ? Double.NaN : num(gp, "media_kernel_ms")};
                }
                porTamanho.add(new Serie("ParallelGPU (só kernel)", CORES[2], true, pts));
            }
            graficos.add(new GraficoLinhas("Tempo × tamanho da entrada — palavra \"" + palavra + "\" (escala log)",
                    "tempo_vs_tamanho_" + palavra, "Tamanho do texto (milhões de caracteres)", "Tempo médio (ms)",
                    porTamanho, true, true));

            TreeSet<Integer> threads = new TreeSet<>();
            d.stream().filter(m -> m.get("metodo").equals("ParallelCPU"))
                    .forEach(m -> threads.add((int) num(m, "threads")));
            if (!threads.isEmpty()) {
                List<Serie> speedups = new ArrayList<>();
                for (int c = 0; c < arquivos.size(); c++) {
                    List<double[]> pts = new ArrayList<>();
                    for (int t : threads) {
                        Map<String, String> p = buscar(d, "ParallelCPU", t, arquivos.get(c));
                        if (p != null) {
                            pts.add(new double[] {t, num(p, "speedup")});
                        }
                    }
                    speedups.add(new Serie(rotulo(arquivos.get(c)), CORES[c % CORES.length], false, pts.toArray(double[][]::new)));
                }
                speedups.add(new Serie("Ideal (linear)", IDEAL, true,
                        new double[][] {{threads.first(), threads.first()}, {threads.last(), threads.last()}}));
                graficos.add(new GraficoLinhas("Speedup do ParallelCPU × nº de threads — palavra \"" + palavra + "\"",
                        "speedup_threads_" + palavra, "Número de threads", "Speedup (tempo serial ÷ tempo paralelo)",
                        speedups, false, false));
            }
        }
        return graficos;
    }

    private static Grafico comparacaoGpu(List<Map<String, String>> atual, List<Map<String, String>> simples) {
        List<Map<String, String>> d = atual.stream().filter(m -> m.get("palavra").equals("the")).toList();
        List<Map<String, String>> s = simples.stream().filter(m -> m.get("palavra").equals("the")).toList();

        Map<String, Double> tamanho = new LinkedHashMap<>();
        d.stream().sorted(Comparator.comparingDouble(m -> num(m, "tamanho_caracteres")))
                .forEach(m -> tamanho.putIfAbsent(m.get("arquivo"), num(m, "tamanho_caracteres") / 1_000_000.0));
        List<String> arquivos = new ArrayList<>(tamanho.keySet());
        int maxThreads = d.stream().filter(m -> m.get("metodo").equals("ParallelCPU"))
                .mapToInt(m -> (int) num(m, "threads")).max().orElse(0);

        List<Serie> series = new ArrayList<>();
        series.add(serie("ParallelCPU (" + maxThreads + " threads)", CORES[1], false, d, "ParallelCPU", maxThreads, "media_ms", arquivos, tamanho));
        series.add(serie("GPU simples", CORES[3], false, s, "ParallelGPU", 0, "media_ms", arquivos, tamanho));
        series.add(serie("GPU com redução", CORES[2], false, d, "ParallelGPU", 0, "media_ms", arquivos, tamanho));
        series.add(serie("Kernel com redução", CORES[2], true, d, "ParallelGPU", 0, "media_kernel_ms", arquivos, tamanho));
        return new GraficoLinhas("GPU: versão simples × com redução — palavra \"the\" (escala log)",
                "gpu_simples_vs_reducao", "Tamanho do texto (milhões de caracteres)", "Tempo médio (ms)",
                series, true, true);
    }

    private static Serie serie(String nome, Color cor, boolean tracejada, List<Map<String, String>> d,
                               String metodo, int threads, String coluna, List<String> arquivos, Map<String, Double> tamanho) {
        double[][] pts = new double[arquivos.size()][];
        for (int c = 0; c < arquivos.size(); c++) {
            Map<String, String> m = buscar(d, metodo, threads, arquivos.get(c));
            pts[c] = new double[] {tamanho.get(arquivos.get(c)), m == null ? Double.NaN : num(m, coluna)};
        }
        return new Serie(nome, cor, tracejada, pts);
    }

    private static String rotulo(String arquivo) {
        return arquivo.replace(".txt", "");
    }

    private static Map<String, String> buscar(List<Map<String, String>> d, String metodo, int threads, String arquivo) {
        return d.stream().filter(m -> m.get("metodo").equals(metodo) && (int) num(m, "threads") == threads
                && m.get("arquivo").equals(arquivo)).findFirst().orElse(null);
    }

    private static String fmt(double v, int casas) {
        NUM.setMinimumFractionDigits(0);
        NUM.setMaximumFractionDigits(casas);
        return NUM.format(v);
    }

    private static void abrirJanela(List<Grafico> graficos) {
        ToolTipManager.sharedInstance().setInitialDelay(0);
        JFrame janela = new JFrame("Contagem de palavras — Serial × ParallelCPU × ParallelGPU");
        JTabbedPane abas = new JTabbedPane();
        for (Grafico g : graficos) {
            abas.addTab(g.arquivo, new PainelGrafico(g));
        }
        janela.setLayout(new BorderLayout());
        janela.add(abas, BorderLayout.CENTER);
        janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        janela.setSize(1150, 720);
        janela.setLocationRelativeTo(null);
        janela.setVisible(true);
    }

    private static final class PainelGrafico extends JComponent {
        private final Grafico grafico;
        private List<Alvo> alvos = List.of();

        PainelGrafico(Grafico grafico) {
            this.grafico = grafico;
            setPreferredSize(new Dimension(1100, 620));
            setToolTipText("");
        }

        @Override
        protected void paintComponent(Graphics g) {
            List<Alvo> novos = new ArrayList<>();
            grafico.desenhar((Graphics2D) g, getWidth(), getHeight(), novos);
            alvos = novos;
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            for (Alvo a : alvos) {
                if (a.area.contains(e.getPoint())) {
                    return a.texto;
                }
            }
            return null;
        }
    }

    private record Alvo(Shape area, String texto) {
    }

    private record Serie(String nome, Color cor, boolean tracejada, double[][] pontos) {
    }

    private abstract static class Grafico {
        static final int ESQ = 90;
        static final int DIR = 40;
        static final int TOPO = 96;
        static final int BASE = 76;

        final String titulo;
        final String arquivo;

        Grafico(String titulo, String arquivo) {
            this.titulo = titulo;
            this.arquivo = arquivo;
        }

        abstract void desenhar(Graphics2D g, int w, int h, List<Alvo> alvos);

        void salvarPng(Path destino, int w, int h) throws IOException {
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            desenhar(g, w, h, new ArrayList<>());
            g.dispose();
            ImageIO.write(img, "png", destino.toFile());
        }

        void preparar(Graphics2D g, int w, int h) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(FUNDO);
            g.fillRect(0, 0, w, h);
            g.setColor(TEXTO);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
            g.drawString(titulo, ESQ, 32);
        }

        void legenda(Graphics2D g, List<String> nomes, List<Color> cores, List<Boolean> tracejadas) {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            FontMetrics fm = g.getFontMetrics();
            int x = ESQ;
            int y = 60;
            for (int i = 0; i < nomes.size(); i++) {
                g.setColor(cores.get(i));
                if (tracejadas.get(i)) {
                    g.setStroke(tracejado());
                    g.draw(new Line2D.Double(x, y - 4, x + 18, y - 4));
                    g.setStroke(new BasicStroke(1));
                } else {
                    g.fillRoundRect(x, y - 10, 12, 12, 4, 4);
                }
                g.setColor(TEXTO_SECUNDARIO);
                g.drawString(nomes.get(i), x + 24, y);
                x += 24 + fm.stringWidth(nomes.get(i)) + 22;
            }
        }

        void rotuloEixoY(Graphics2D g, String texto, int h) {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.setColor(TEXTO_SECUNDARIO);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(22, TOPO + (h - TOPO - BASE) / 2.0 + g.getFontMetrics().stringWidth(texto) / 2.0);
            g2.rotate(-Math.PI / 2);
            g2.drawString(texto, 0, 0);
            g2.dispose();
        }

        static Stroke tracejado() {
            return new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {6f, 5f}, 0f);
        }
    }

    private static final class Escala {
        final boolean log;
        final double min;
        final double max;
        final double pixelMin;
        final double pixelMax;

        Escala(boolean log, double min, double max, double pixelMin, double pixelMax) {
            this(log, min, max, pixelMin, pixelMax, true);
        }

        Escala(boolean log, double min, double max, double pixelMin, double pixelMax, boolean arredondar) {
            this.log = log;
            if (log) {
                this.min = min / 1.3;
                this.max = max * 1.3;
            } else if (!arredondar) {
                this.min = min;
                this.max = max;
            } else {
                double passo = passoLinear(max - min);
                this.min = Math.floor(min / passo) * passo;
                this.max = Math.ceil(max / passo) * passo;
            }
            this.pixelMin = pixelMin;
            this.pixelMax = pixelMax;
        }

        double px(double v) {
            double t = log ? (Math.log10(v) - Math.log10(min)) / (Math.log10(max) - Math.log10(min))
                    : (v - min) / (max - min);
            return pixelMin + t * (pixelMax - pixelMin);
        }

        List<Double> marcas() {
            List<Double> m = new ArrayList<>();
            if (log) {
                double decadas = Math.log10(max / min);
                double[] mult = decadas <= 3.5 ? new double[] {1, 2, 5} : new double[] {1};
                for (double d = Math.pow(10, Math.floor(Math.log10(min))); d <= max; d *= 10) {
                    for (double k : mult) {
                        if (d * k >= min && d * k <= max) {
                            m.add(d * k);
                        }
                    }
                }
            } else {
                double passo = passoLinear(max - min);
                for (double v = min; v <= max + passo / 1000; v += passo) {
                    m.add(v);
                }
            }
            return m;
        }

        static double passoLinear(double intervalo) {
            if (intervalo <= 0) {
                return 1;
            }
            double bruto = intervalo / 5;
            double mag = Math.pow(10, Math.floor(Math.log10(bruto)));
            double r = bruto / mag;
            return (r <= 1 ? 1 : r <= 2 ? 2 : r <= 5 ? 5 : 10) * mag;
        }
    }

    private static final class GraficoBarras extends Grafico {
        private final String eixoY;
        private final List<String> categorias;
        private final List<String> series;
        private final double[][] valores;
        private final double[][] erros;

        GraficoBarras(String titulo, String arquivo, String eixoY, List<String> categorias, List<String> series,
                      double[][] valores, double[][] erros) {
            super(titulo, arquivo);
            this.eixoY = eixoY;
            this.categorias = categorias;
            this.series = series;
            this.valores = valores;
            this.erros = erros;
        }

        @Override
        void desenhar(Graphics2D g, int w, int h, List<Alvo> alvos) {
            preparar(g, w, h);
            List<Color> cores = new ArrayList<>();
            List<Boolean> tr = new ArrayList<>();
            for (int i = 0; i < series.size(); i++) {
                cores.add(CORES[i]);
                tr.add(false);
            }
            legenda(g, series, cores, tr);
            rotuloEixoY(g, eixoY, h);

            double max = 0;
            for (int s = 0; s < valores.length; s++) {
                for (int c = 0; c < valores[s].length; c++) {
                    if (!Double.isNaN(valores[s][c])) {
                        max = Math.max(max, valores[s][c] + erros[s][c]);
                    }
                }
            }
            int baseY = h - BASE;
            Escala y = new Escala(false, 0, max == 0 ? 1 : max * 1.05, baseY, TOPO);
            grade(g, y, w);

            double slot = (double) (w - ESQ - DIR) / categorias.size();
            double larguraGrupo = slot * 0.7;
            double gap = 2;
            double larguraBarra = Math.min(48, (larguraGrupo - gap * (series.size() - 1)) / series.size());
            double ocupado = larguraBarra * series.size() + gap * (series.size() - 1);

            for (int c = 0; c < categorias.size(); c++) {
                double x0 = ESQ + slot * c + (slot - ocupado) / 2;
                for (int s = 0; s < series.size(); s++) {
                    double v = valores[s][c];
                    if (Double.isNaN(v)) {
                        continue;
                    }
                    double x = x0 + s * (larguraBarra + gap);
                    double topo = y.px(v);
                    double altura = Math.max(1, baseY - topo);
                    g.setColor(CORES[s]);
                    g.fill(barraArredondada(x, baseY - altura, larguraBarra, altura));

                    if (erros[s][c] > 0) {
                        double ya = y.px(v + erros[s][c]);
                        double yb = y.px(Math.max(0, v - erros[s][c]));
                        double xm = x + larguraBarra / 2;
                        g.setColor(TEXTO);
                        g.setStroke(new BasicStroke(1.2f));
                        g.draw(new Line2D.Double(xm, ya, xm, yb));
                        g.draw(new Line2D.Double(xm - 4, ya, xm + 4, ya));
                        g.draw(new Line2D.Double(xm - 4, yb, xm + 4, yb));
                        g.setStroke(new BasicStroke(1));
                    }
                    alvos.add(new Alvo(new Rectangle2D.Double(x - 2, TOPO, larguraBarra + 4, baseY - TOPO),
                            "<html><b>" + series.get(s) + "</b><br>" + categorias.get(c).replace("\n", " — ")
                                    + "<br>média: " + fmt(v, 3) + " ms<br>desvio: " + fmt(erros[s][c], 3) + " ms</html>"));
                }
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
                FontMetrics fm = g.getFontMetrics();
                String[] partes = categorias.get(c).split("\n");
                double cx = ESQ + slot * c + slot / 2;
                for (int k = 0; k < partes.length; k++) {
                    g.setColor(k == 0 ? TEXTO : TEXTO_SECUNDARIO);
                    g.drawString(partes[k], (float) (cx - fm.stringWidth(partes[k]) / 2.0), baseY + 22 + k * 17);
                }
            }
            g.setColor(EIXO);
            g.draw(new Line2D.Double(ESQ, baseY, w - DIR, baseY));
        }

        private static Shape barraArredondada(double x, double y, double w, double h) {
            double r = Math.min(4, Math.min(w / 2, h));
            Path2D p = new Path2D.Double();
            p.moveTo(x, y + h);
            p.lineTo(x, y + r);
            p.quadTo(x, y, x + r, y);
            p.lineTo(x + w - r, y);
            p.quadTo(x + w, y, x + w, y + r);
            p.lineTo(x + w, y + h);
            p.closePath();
            return p;
        }

        private void grade(Graphics2D g, Escala y, int w) {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            FontMetrics fm = g.getFontMetrics();
            for (double v : y.marcas()) {
                double py = y.px(v);
                g.setColor(GRADE);
                g.draw(new Line2D.Double(ESQ, py, w - DIR, py));
                String s = fmt(v, 2);
                g.setColor(TEXTO_SECUNDARIO);
                g.drawString(s, ESQ - 8 - fm.stringWidth(s), (float) py + 4);
            }
        }
    }

    private static final class GraficoLinhas extends Grafico {
        private final String eixoX;
        private final String eixoY;
        private final List<Serie> series;
        private final boolean logX;
        private final boolean logY;

        GraficoLinhas(String titulo, String arquivo, String eixoX, String eixoY, List<Serie> series,
                      boolean logX, boolean logY) {
            super(titulo, arquivo);
            this.eixoX = eixoX;
            this.eixoY = eixoY;
            this.series = series;
            this.logX = logX;
            this.logY = logY;
        }

        @Override
        void desenhar(Graphics2D g, int w, int h, List<Alvo> alvos) {
            preparar(g, w, h);
            legenda(g, series.stream().map(Serie::nome).toList(), series.stream().map(Serie::cor).toList(),
                    series.stream().map(Serie::tracejada).toList());
            rotuloEixoY(g, eixoY, h);

            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for (Serie s : series) {
                for (double[] p : s.pontos) {
                    if (valido(p)) {
                        minX = Math.min(minX, p[0]);
                        maxX = Math.max(maxX, p[0]);
                        minY = Math.min(minY, p[1]);
                        maxY = Math.max(maxY, p[1]);
                    }
                }
            }
            if (minX > maxX) {
                return;
            }
            int baseY = h - BASE;
            Escala ex = new Escala(logX, minX, maxX, ESQ + 30, w - DIR - 30, false);
            Escala ey = new Escala(logY, logY ? minY : 0, maxY * (logY ? 1 : 1.05), baseY, TOPO);

            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            FontMetrics fm = g.getFontMetrics();
            for (double v : ey.marcas()) {
                double py = ey.px(v);
                g.setColor(GRADE);
                g.draw(new Line2D.Double(ESQ, py, w - DIR, py));
                String s = fmt(v, 3);
                g.setColor(TEXTO_SECUNDARIO);
                g.drawString(s, ESQ - 8 - fm.stringWidth(s), (float) py + 4);
            }
            List<Double> marcasX = logX ? ex.marcas() : marcasInteiras(series);
            for (double v : marcasX) {
                double px = ex.px(v);
                if (px < ESQ || px > w - DIR) {
                    continue;
                }
                String s = fmt(v, 3);
                g.setColor(TEXTO_SECUNDARIO);
                g.drawString(s, (float) (px - fm.stringWidth(s) / 2.0), baseY + 20);
                g.setColor(EIXO);
                g.draw(new Line2D.Double(px, baseY, px, baseY + 5));
            }
            g.setColor(EIXO);
            g.draw(new Line2D.Double(ESQ, baseY, w - DIR, baseY));
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.setColor(TEXTO_SECUNDARIO);
            g.drawString(eixoX, (float) (ESQ + (w - ESQ - DIR) / 2.0 - g.getFontMetrics().stringWidth(eixoX) / 2.0), baseY + 48);

            for (Serie s : series) {
                Path2D linha = new Path2D.Double();
                boolean primeiro = true;
                for (double[] p : s.pontos) {
                    if (!valido(p)) {
                        continue;
                    }
                    if (primeiro) {
                        linha.moveTo(ex.px(p[0]), ey.px(p[1]));
                        primeiro = false;
                    } else {
                        linha.lineTo(ex.px(p[0]), ey.px(p[1]));
                    }
                }
                g.setColor(s.cor);
                g.setStroke(s.tracejada ? tracejado() : new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(linha);
                g.setStroke(new BasicStroke(1));
                if (s.nome.startsWith("Ideal")) {
                    continue;
                }
                for (double[] p : s.pontos) {
                    if (!valido(p)) {
                        continue;
                    }
                    double px = ex.px(p[0]);
                    double py = ey.px(p[1]);
                    g.setColor(FUNDO);
                    g.fill(new Ellipse2D.Double(px - 6, py - 6, 12, 12));
                    g.setColor(s.cor);
                    g.fill(new Ellipse2D.Double(px - 4.5, py - 4.5, 9, 9));
                    alvos.add(new Alvo(new Ellipse2D.Double(px - 10, py - 10, 20, 20),
                            "<html><b>" + s.nome + "</b><br>" + eixoX + ": " + fmt(p[0], 3)
                                    + "<br>" + eixoY + ": " + fmt(p[1], 3) + "</html>"));
                }
            }
        }

        private static boolean valido(double[] p) {
            return p != null && !Double.isNaN(p[0]) && !Double.isNaN(p[1]) && p[1] > 0;
        }

        private static List<Double> marcasInteiras(List<Serie> series) {
            TreeSet<Double> xs = new TreeSet<>();
            for (Serie s : series) {
                for (double[] p : s.pontos) {
                    xs.add(p[0]);
                }
            }
            return new ArrayList<>(xs);
        }
    }
}
