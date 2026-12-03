package contagem;

public class Main {
    public static void main(String[] args) {
        long inicio = System.nanoTime();
        ParallelGPU gpu = new ParallelGPU();
        double ms = (System.nanoTime() - inicio) / 1_000_000.0;

        System.out.println("GPU: " + gpu.getNomeDispositivo());
        System.out.printf("Kernel compilado em %.1f ms%n", ms);
        gpu.fechar();
    }
}