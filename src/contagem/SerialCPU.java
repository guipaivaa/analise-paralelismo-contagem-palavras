package contagem;

public class SerialCPU {
    /**
     * Conta quantas palavras iguais a "alvo" existem em t[de..ate)
     */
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
}