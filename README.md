# Análise comparativa de algoritmos com uso de paralelismo

**Disciplina:** Computação Paralela e Concorrente — UNIFOR\
**Dupla:** Guilherme Paiva de Medeiros · Henrique Chaves Macêdo\
**Repositório:** https://github.com/guipaivaa/analise-paralelismo-contagem-palavras

---

## Resumo

Este trabalho compara três implementações em Java de um mesmo problema, contar quantas vezes uma palavra aparece em um texto: uma versão **serial na CPU** (SerialCPU), uma versão **paralela na CPU** com pool de threads (ParallelCPU) e uma versão **paralela na GPU** com OpenCL (ParallelGPU, via JOCL 2.0.4). Os métodos foram executados sobre três livros do Projeto Gutenberg (0,88 a 2,17 milhões de caracteres) e sobre dois textos sintéticos maiores (21,5 e 86,2 milhões de caracteres), com 5 execuções por configuração e variando o número de threads de 1 a 12. Os três métodos produziram contagens idênticas em todas as 350 medições. Em textos pequenos, CPU paralela e GPU ficam próximas, com speedup de 3× a 5× sobre o serial. No maior texto, a GPU chegou a **11,3×** e a CPU com 12 threads a **8,2×**. O principal fator de desempenho da GPU foi a transferência de dados: a primeira versão, que devolvia um resultado por caractere, era mais lenta que a CPU em todos os casos, e a soma por redução dentro da GPU a tornou de 4 a 8 vezes mais rápida.

## Introdução

Contar palavras é um problema simples de propósito. Isso permite concentrar a análise na **forma de executar** e não no algoritmo. Foram implementados três métodos:

| Método | Abordagem |
|---|---|
| **SerialCPU** | Um único loop percorre o texto alternando dois movimentos: pula separadores (espaço, pontuação) e depois avança até o fim da palavra. Com a palavra delimitada, compara primeiro o tamanho e, só se bater, letra por letra. |
| **ParallelCPU** | Um `ExecutorService` com N threads. O texto é dividido em N pedaços de tamanho parecido; cada corte é empurrado para frente até cair entre duas palavras, para nenhuma ser partida. Cada thread executa a mesma rotina do SerialCPU no seu pedaço, e os resultados (`Future<Integer>`) são somados. |
| **ParallelGPU** | Um kernel OpenCL com **um work-item por posição do texto**. Cada work-item verifica se a palavra começa exatamente na sua posição e confere os vizinhos (o caractere anterior e o seguinte não podem ser letras). Os resultados são somados por **redução em árvore** na memória local de cada work-group de 256 itens, e a CPU soma apenas um valor parcial por grupo. |

**Regra de contagem (igual nos três métodos).** Uma palavra é uma sequência de letras ou dígitos (`Character.isLetterOrDigit`), e a comparação ignora maiúsculas e minúsculas. Assim, buscando `the`, contam "The" e "THE", mas não "other" nem "theory". Como a regra é a mesma, os três métodos devem retornar exatamente o mesmo número, e o framework de teste confere isso a cada execução.

**Preparação do texto.** A leitura do arquivo e a conversão para minúsculas são feitas uma única vez, fora da medição de tempo. A CPU usa o texto como `char[]`. Para a GPU, o texto é convertido em `byte[]` (1 byte por caractere, metade dos dados a transferir): caracteres ASCII ficam iguais, letras acentuadas viram um valor ≥ 128 (tratado como letra no kernel) e outros símbolos não-ASCII viram espaço. Um teste comparou, posição por posição, a classificação "é letra?" nas duas versões dos três livros, com 0 divergências.

## Metodologia

### Ambiente de testes

| Item | Valor |
|---|---|
| Processador | Intel Core i5-1235U (12ª geração): 10 núcleos, sendo 2 de desempenho e 8 de eficiência, num total de 12 threads |
| GPU | Intel Iris Xe Graphics (integrada) |
| Memória | 12 GB |
| Sistema | Windows 11 |
| Java | Eclipse Temurin 17.0.20 |
| OpenCL | JOCL 2.0.4 |

### Conjuntos de dados

| Texto | Caracteres | Idioma | Origem |
|---|---|---|---|
| Dracula-165307 | 881.021 | inglês | amostra fornecida |
| MobyDick-217452 | 1.260.539 | inglês | amostra fornecida |
| DonQuixote-388208 | 2.168.073 | espanhol | amostra fornecida |
| Combinado_x5 | 21.548.180 | misto | os três livros concatenados 5 vezes, gerado em memória |
| Combinado_x20 | 86.192.720 | misto | os três livros concatenados 20 vezes, gerado em memória |

Os textos combinados foram criados porque, com 1 a 2 MB, o custo fixo de criar tarefas e de transferir dados para a GPU domina o tempo total e esconde o efeito do paralelismo. A natureza dos textos também varia: Dom Quixote está em espanhol (com muitos caracteres acentuados), de modo que `the` aparece apenas 188 vezes, quase todas no cabeçalho em inglês do Projeto Gutenberg.

Palavras buscadas: `the` (muito frequente) e `love` (pouco frequente).

### Procedimento

1. Cada texto é lido e normalizado antes de iniciar o cronômetro.
2. Os pools de threads (1, 2, 4, 8 e 12 threads) e a GPU são inicializados **uma única vez**, antes das medições.
3. Para cada texto e palavra, roda-se uma execução de **aquecimento**, que não é gravada. Testes preliminares mostraram que as primeiras execuções são até 3 vezes mais lentas por causa da compilação JIT do Java: em 20 rodadas do SerialCPU no Drácula, a média caiu de 5,61 ms (todas) para 4,39 ms (descartando as 3 primeiras).
4. Em seguida, **5 execuções**. Em cada uma, os métodos são executados **intercalados**: SerialCPU, ParallelCPU com 1, 2, 4, 8 e 12 threads, e ParallelGPU. Assim, uma oscilação momentânea do sistema afeta todos os métodos e não apenas um.
5. O tempo é medido com `System.nanoTime()`. Na GPU, o tempo total inclui a cópia do texto para a GPU, a execução do kernel, a leitura dos parciais e a soma final. O tempo só do kernel é medido à parte pelo *profiling* do OpenCL.
6. Total: 5 textos × 2 palavras × 5 execuções × 7 configurações = **350 medições**, gravadas em `resultados/resultados.csv`.

### Análise estatística

As 5 execuções de cada configuração (método, threads, texto e palavra) foram agrupadas em `resultados/resumo.csv`, com:

- **média** do tempo;
- **desvio padrão amostral**: √( Σ(x − média)² / (n − 1) ), que mostra a estabilidade da medição;
- **mínimo e máximo**;
- **speedup** = tempo médio do SerialCPU ÷ tempo médio do método, no mesmo texto e palavra.

Os gráficos foram gerados em Java (Swing/Java2D) a partir do `resumo.csv`.

## Resultados e Discussão

### Corretude

Os três métodos retornaram a mesma contagem em todas as 350 medições:

| Texto | `the` | `love` |
|---|---|---|
| Dracula | 8.104 | 84 |
| MobyDick | 14.727 | 24 |
| DonQuixote | 188 | 0 |
| Combinado_x5 | 115.095 | 540 |
| Combinado_x20 | 460.380 | 2.160 |

### Tempo médio por método

Palavra `the`, média ± desvio padrão de 5 execuções:

| Texto | SerialCPU | ParallelCPU (12 threads) | ParallelGPU | Speedup CPU | Speedup GPU |
|---|---|---|---|---|---|
| Dracula | 5,80 ± 0,15 ms | 1,88 ± 0,09 ms | **1,60 ± 0,06 ms** | 3,1× | 3,6× |
| MobyDick | 8,67 ± 0,84 ms | **2,24 ± 0,24 ms** | 2,46 ± 0,31 ms | 3,9× | 3,5× |
| DonQuixote | 14,98 ± 2,31 ms | 3,63 ± 0,55 ms | **2,95 ± 0,44 ms** | 4,1× | 5,1× |
| Combinado_x5 | 251,6 ± 11,2 ms | 37,4 ± 6,7 ms | **20,4 ± 2,5 ms** | 6,7× | 12,3× |
| Combinado_x20 | 674,8 ± 193,1 ms | 82,5 ± 21,6 ms | **59,9 ± 3,6 ms** | 8,2× | 11,3× |

![Tempo por arquivo](graficos/tempo_por_arquivo_the.png)

![Tempo x tamanho](graficos/tempo_vs_tamanho_the.png)

**Textos pequenos (até ~2 milhões de caracteres).** CPU paralela e GPU ficam muito próximas, de 1,6 a 3,6 ms, e a vencedora alterna conforme o texto. Nesse tamanho o trabalho útil é pequeno, e os custos fixos pesam: na CPU, dividir o texto, entregar as tarefas ao pool e esperar os `Future`; na GPU, criar os buffers e copiar o texto. No Drácula, o kernel levou só 0,40 ms dos 1,60 ms totais: **75% do tempo da GPU foi transferência e preparação**.

**Textos grandes.** A GPU passa à frente com clareza (12,3× e 11,3× contra 6,7× e 8,2× da CPU). Com dezenas de milhões de caracteres, o custo fixo se dilui. No Combinado_x20 o kernel representa 37,6 dos 59,9 ms (63%).

**Frequência da palavra.** Buscar `the` (460 mil ocorrências no maior texto) ou `love` (2.160) praticamente não muda o tempo, porque o custo dominante é percorrer o texto inteiro, e não contar os acertos.

### Escalabilidade da CPU (número de threads)

| Threads | Dracula | MobyDick | DonQuixote | Combinado_x5 | Combinado_x20 |
|---|---|---|---|---|---|
| 1 | 0,95× | 0,93× | 0,96× | 1,02× | 1,13× |
| 2 | 1,79× | 1,50× | 1,58× | 1,86× | 1,90× |
| 4 | 2,68× | 2,73× | 2,89× | 3,37× | 3,28× |
| 8 | 2,82× | 3,92× | 4,50× | 6,24× | 6,35× |
| 12 | 3,08× | 3,88× | 4,13× | 6,72× | 8,18× |

![Speedup x threads](graficos/speedup_threads_the.png)

- **Com 1 thread, o ParallelCPU é 4% a 7% mais lento que o serial** nos textos pequenos. É o mesmo trabalho, acrescido do custo de usar o pool. Esse é o "preço" do paralelismo sem nenhum ganho.
- **O speedup cresce menos que o número de threads.** No Drácula, passar de 4 para 12 threads quase não ajuda (2,7× → 3,1×). Isso é a **lei de Amdahl**: a parte não paralelizável (dividir, disparar, juntar) passa a dominar quando cada thread recebe pouco trabalho. Quanto maior o texto, mais próximo do ideal: o Combinado_x20 chega a 8,2× com 12 threads.
- **Núcleos heterogêneos.** O i5-1235U tem só 2 núcleos de desempenho; os outros 8 são núcleos de eficiência, mais lentos. Como todas as threads recebem pedaços do mesmo tamanho, as que caem em núcleos lentos terminam por último, e o tempo total é o da thread mais lenta. Isso ajuda a explicar por que o speedup fica longe de 12×. Além disso, o problema é limitado pela **largura de banda da memória**: há pouca conta por caractere lido.

### GPU: versão simples × versão com redução

A primeira versão do kernel gravava um resultado (0 ou 1) **por caractere** e a CPU somava esse vetor. Isso exigia trazer de volta da GPU 4 bytes por caractere, ou seja, 345 MB no Combinado_x20, 4 vezes o tamanho do próprio texto. A versão final soma os resultados dentro da GPU, em árvore, na memória local de cada grupo de 256 work-items, e devolve só um número por grupo.

| Texto (`the`) | GPU simples | GPU com redução | Ganho |
|---|---|---|---|
| Dracula | 9,71 ms | 1,60 ms | 6,1× |
| MobyDick | 4,56 ms | 2,46 ms | 1,9× |
| DonQuixote | 9,77 ms | 2,95 ms | 3,3× |
| Combinado_x5 | 118,3 ms | 20,4 ms | 5,8× |
| Combinado_x20 | 248,7 ms | 59,9 ms | 4,2× |

![GPU simples x redução](graficos/gpu_simples_vs_reducao.png)

Na versão simples, a GPU era **mais lenta que a CPU paralela em todos os textos**, embora seu kernel já fosse o cálculo mais rápido de todos. A mudança não alterou o cálculo; só reduziu os dados transferidos. Esse é o resultado mais importante do trabalho: **na GPU, mover dados pode custar mais do que processá-los**.

### Custo de inicialização da GPU

Encontrar a GPU, criar o contexto e compilar o kernel levou entre **370 ms e 3,6 s**. O tempo maior ocorre na primeira execução, e as seguintes aproveitam o cache de compilação do driver. Esse custo acontece uma única vez e por isso ficou fora das medições de cada contagem. Se fosse incluído, como no exemplo do enunciado (GPU em 2705 ms), a GPU só compensaria para textos muito maiores ou para muitas buscas seguidas.

### Variabilidade das medições

O desvio padrão foi baixo na maioria das configurações, mas alto no SerialCPU dos textos grandes (± 193 ms no Combinado_x20, com uma execução de 1.018 ms contra ~570 ms nas demais). Num notebook, a frequência do processador varia com temperatura e energia, e execuções longas são mais expostas a isso. A GPU teve o menor desvio relativo de todos os métodos (± 3,6 ms em 59,9 ms).

## Conclusão

Os três métodos produziram resultados idênticos, o que valida a divisão do texto entre threads e a verificação de vizinhos no kernel. O paralelismo compensou em todos os tamanhos testados, mas o ganho depende fortemente do volume de dados:

- **Textos pequenos (até ~2 milhões de caracteres):** CPU paralela e GPU são equivalentes (3× a 5×). Os custos fixos dominam, e a CPU paralela é a opção mais simples, sem o custo de inicialização do OpenCL.
- **Textos grandes (dezenas de milhões de caracteres):** a GPU é a mais rápida (11× a 12×), à frente da CPU com 12 threads (7× a 8×).
- **Mais threads não significa ganho proporcional:** o speedup da CPU satura por causa das partes seriais (lei de Amdahl), da memória e dos núcleos de eficiência do processador.
- **Na GPU, a transferência de dados é decisiva:** só a redução dentro da GPU tornou a versão OpenCL competitiva.

Como trabalho futuro, seria possível balancear a carga entre núcleos de desempenho e de eficiência (dividindo o texto em mais pedaços do que threads), reaproveitar o texto já copiado para a GPU em várias buscas, e repetir os testes numa GPU dedicada.

## Referências

- JOCL — Java bindings for OpenCL. http://www.jocl.org/
- KHRONOS GROUP. *The OpenCL Specification*. https://www.khronos.org/opencl/
- ORACLE. *Java SE 17 — pacote `java.util.concurrent`*. https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/package-summary.html
- PROJETO GUTENBERG (textos das amostras). https://www.gutenberg.org/
- AMDAHL, G. M. Validity of the single processor approach to achieving large scale computing capabilities. *AFIPS Conference Proceedings*, v. 30, p. 483–485, 1967.
- INTEL. *12th Generation Intel Core Processors* (arquitetura híbrida de núcleos P e E). https://www.intel.com/

---

## Como executar

### Requisitos
- **JDK 17 ou superior**, com `java` e `javac` no PATH.
- **Biblioteca JOCL 2.0.4:** o arquivo `jocl-2.0.4.jar` deve ficar em **`lib/jocl-2.0.4.jar`**. Ele já está incluído no repositório e contém as bibliotecas nativas para Windows, Linux e macOS de 64 bits; não é preciso instalar mais nada do JOCL.
- **Driver de vídeo com suporte a OpenCL** para o método ParallelGPU. No Windows, o `OpenCL.dll` é instalado junto com o driver da Intel, NVIDIA ou AMD.
- Os textos de entrada ficam em **`amostras/`**.

### Estrutura

```
├── amostras/              textos de entrada (.txt)
├── lib/jocl-2.0.4.jar     biblioteca OpenCL para Java
├── src/contagem/
│   ├── Main.java          arquivo + palavra, ou benchmark
│   ├── Texto.java         leitura, normalização e bytes
│   ├── SerialCPU.java     versão serial
│   ├── ParallelCPU.java   versão paralela com pool de threads
│   ├── ParallelGPU.java   versão OpenCL (com o kernel)
│   ├── Benchmark.java     framework de teste e geração do CSV
│   ├── Resumo.java        média, desvio padrão e speedup
│   └── Graficos.java      gráficos em Swing/Java2D
├── resultados/            CSV gerados
├── graficos/              PNG gerados
├── compilar.bat
├── executar.bat           (Windows)
└── executar.sh            (Linux/macOS)
```

### Windows (linha de comando)

```bat
compilar.bat
executar.bat amostras\MobyDick-217452.txt whale
executar.bat benchmark
executar.bat resumo
executar.bat graficos
```

### Linux / macOS

```sh
chmod +x executar.sh
./executar.sh amostras/MobyDick-217452.txt whale
./executar.sh benchmark
./executar.sh resumo
./executar.sh graficos
```

### IntelliJ IDEA

1. Abra a pasta do projeto.
2. Adicione o jar: *File → Project Structure → Modules → Dependencies → + → JARs or Directories* e escolha `lib/jocl-2.0.4.jar`.
3. Rode a classe desejada: `contagem.Main` (com os argumentos `amostras/Dracula-165307.txt the`, ou sem argumentos para o benchmark), `contagem.Resumo` ou `contagem.Graficos`.

O *Working directory* deve ser a pasta raiz do projeto, para que `amostras/` e `resultados/` sejam encontradas.

### Exemplo de saída (modo direto)

```
Arquivo: MobyDick-217452.txt (1260539 caracteres) | palavra: "whale"

SerialCPU: 1244 ocorrências em 5,37 ms
ParallelCPU: 1244 ocorrências em 1,62 ms (12 threads)
ParallelGPU: 1244 ocorrências em 2,03 ms (kernel: 0,76 ms)

GPU: Intel(R) Iris(R) Xe Graphics
Inicialização do OpenCL (uma vez): 370,6 ms
```

O benchmark completo leva cerca de 1 minuto e grava `resultados/resultados.csv`. Depois, `resumo` gera `resultados/resumo.csv` e `graficos` gera as imagens em `graficos/`.

---

## Anexos — códigos das implementações

O código completo está em [`src/contagem/`](src/contagem/). Abaixo, os trechos centrais de cada método.

### SerialCPU — contagem palavra por palavra

```java
public static int contarPalavras(char[] t, int de, int ate, char[] alvo) {
    int conta = 0;
    int i = de;

    while (i < ate) {
        while (i < ate && !Texto.ehLetra(t[i])) {
            i++;
        }

        int inicio = i;

        while (i < ate && Texto.ehLetra(t[i])) {
            i++;
        }

        if (i - inicio == alvo.length) {
            boolean iguais = true;
            for (int j = 0; j < alvo.length; j++) {
                if (t[inicio + j] != alvo[j]) {
                    iguais = false;
                    break;
                }
            }
            if (iguais) {
                conta++;
            }
        }
    }
    return conta;
}
```

### ParallelCPU — divisão do texto e pool de threads

```java
int[] limites = new int[nThreads + 1];
limites[nThreads] = t.length;

for (int k = 1; k < nThreads; k++) {
    int corte = (int) ((long) t.length * k / nThreads);
    corte = Math.max(corte, limites[k - 1]);
    while (corte < t.length
            && Texto.ehLetra(t[corte - 1])
            && Texto.ehLetra(t[corte])) {
        corte++;
    }
    limites[k] = corte;
}

List<Future<Integer>> partes = new ArrayList<>();
for (int k = 0; k < nThreads; k++) {
    int de = limites[k];
    int ate = limites[k + 1];
    partes.add(pool.submit(
            () -> SerialCPU.contarPalavras(t, de, ate, alvo)));
}

int total = 0;
for (Future<Integer> f : partes) {
    total += f.get();
}
```

### ParallelGPU — kernel OpenCL com redução

```c
inline int ehLetra(uchar c) {
    return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c >= 128;
}

__kernel void contar(__global const uchar* texto, const int n,
                     __global const uchar* palavra, const int m,
                     __global int* parciais, __local int* soma) {
    int i = get_global_id(0);
    int lid = get_local_id(0);

    int achou = 0;
    if (i + m <= n) {
        achou = 1;
        for (int j = 0; j < m; j++) {
            if (texto[i + j] != palavra[j]) {
                achou = 0;
                break;
            }
        }
        if (achou && i > 0 && ehLetra(texto[i - 1])) achou = 0;
        if (achou && i + m < n && ehLetra(texto[i + m])) achou = 0;
    }

    soma[lid] = achou;
    barrier(CLK_LOCAL_MEM_FENCE);

    for (int s = get_local_size(0) / 2; s > 0; s /= 2) {
        if (lid < s) {
            soma[lid] += soma[lid + s];
        }
        barrier(CLK_LOCAL_MEM_FENCE);
    }

    if (lid == 0) {
        parciais[get_group_id(0)] = soma[0];
    }
}
```

### ParallelGPU — lado Java (JOCL)

```java
cl_mem memTexto = clCreateBuffer(contexto,
        CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
        n, Pointer.to(texto), null);
cl_mem memPalavra = clCreateBuffer(contexto,
        CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
        m, Pointer.to(palavra), null);
cl_mem memParciais = clCreateBuffer(contexto, CL_MEM_WRITE_ONLY,
        (long) Sizeof.cl_int * grupos, null, null);

clSetKernelArg(kernel, 0, Sizeof.cl_mem, Pointer.to(memTexto));
clSetKernelArg(kernel, 1, Sizeof.cl_int, Pointer.to(new int[]{n}));
clSetKernelArg(kernel, 2, Sizeof.cl_mem, Pointer.to(memPalavra));
clSetKernelArg(kernel, 3, Sizeof.cl_int, Pointer.to(new int[]{m}));
clSetKernelArg(kernel, 4, Sizeof.cl_mem, Pointer.to(memParciais));
clSetKernelArg(kernel, 5, (long) Sizeof.cl_int * tamanhoGrupo, null);

cl_event evento = new cl_event();
clEnqueueNDRangeKernel(fila, kernel, 1, null,
        new long[]{global}, new long[]{tamanhoGrupo},
        0, null, evento);

int[] parciais = new int[grupos];
clEnqueueReadBuffer(fila, memParciais, CL_TRUE, 0,
        (long) Sizeof.cl_int * grupos,
        Pointer.to(parciais), 0, null, null);
```

---

**Link do projeto no GitHub:** https://github.com/guipaivaa/analise-paralelismo-contagem-palavras
