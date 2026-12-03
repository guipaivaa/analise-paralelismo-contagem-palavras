package contagem;

import org.jocl.*;

import static org.jocl.CL.*;

public class ParallelGPU {

    private static final String KERNEL = """
            inline int ehLetra(uchar c) {
                return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c >= 128;
            }

            __kernel void contar(__global const uchar* texto, const int n,
                                 __global const uchar* palavra, const int m,
                                 __global int* resultado) {
                int i = get_global_id(0);
                resultado[i] = 0;
                if (i + m > n) return;
                for (int j = 0; j < m; j++) {
                    if (texto[i + j] != palavra[j]) return;
                }
                if (i > 0 && ehLetra(texto[i - 1])) return;
                if (i + m < n && ehLetra(texto[i + m])) return;
                resultado[i] = 1;
            }
            """;

    private final cl_context contexto;
    private final cl_command_queue fila;
    private final cl_program programa;
    private final cl_kernel kernel;
    private final String nomeDispositivo;
    private double ultimoTempoKernelMs;

    public ParallelGPU() {
        CL.setExceptionsEnabled(true);

        cl_platform_id[] plataformas = new cl_platform_id[1];
        clGetPlatformIDs(1, plataformas, null);
        cl_platform_id plataforma = plataformas[0];

        cl_device_id[] dispositivos = new cl_device_id[1];
        clGetDeviceIDs(plataforma, CL_DEVICE_TYPE_GPU, 1, dispositivos, null);
        cl_device_id dispositivo = dispositivos[0];

        byte[] nome = new byte[256];
        clGetDeviceInfo(dispositivo, CL_DEVICE_NAME, nome.length, Pointer.to(nome), null);
        this.nomeDispositivo = new String(nome).trim();

        cl_context_properties propriedades = new cl_context_properties();
        propriedades.addProperty(CL_CONTEXT_PLATFORM, plataforma);
        this.contexto = clCreateContext(propriedades, 1, new cl_device_id[]{dispositivo}, null, null, null);
        this.fila = clCreateCommandQueue(contexto, dispositivo, CL_QUEUE_PROFILING_ENABLE, null);

        this.programa = clCreateProgramWithSource(contexto, 1, new String[]{KERNEL}, null, null);
        clBuildProgram(programa, 0, null, null, null, null);
        this.kernel = clCreateKernel(programa, "contar", null);
    }

    public int contar(byte[] texto, byte[] palavra) {
        int n = texto.length;
        int m = palavra.length;

        cl_mem memTexto = clCreateBuffer(contexto, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                n, Pointer.to(texto), null);
        cl_mem memPalavra = clCreateBuffer(contexto, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                m, Pointer.to(palavra), null);
        cl_mem memResultado = clCreateBuffer(contexto, CL_MEM_WRITE_ONLY,
                (long) Sizeof.cl_int * n, null, null);

        clSetKernelArg(kernel, 0, Sizeof.cl_mem, Pointer.to(memTexto));
        clSetKernelArg(kernel, 1, Sizeof.cl_int, Pointer.to(new int[]{n}));
        clSetKernelArg(kernel, 2, Sizeof.cl_mem, Pointer.to(memPalavra));
        clSetKernelArg(kernel, 3, Sizeof.cl_int, Pointer.to(new int[]{m}));
        clSetKernelArg(kernel, 4, Sizeof.cl_mem, Pointer.to(memResultado));

        cl_event evento = new cl_event();
        clEnqueueNDRangeKernel(fila, kernel, 1, null, new long[]{n}, null, 0, null, evento);

        int[] resultado = new int[n];
        clEnqueueReadBuffer(fila, memResultado, CL_TRUE, 0, (long) Sizeof.cl_int * n,
                Pointer.to(resultado), 0, null, null);

        int total = 0;
        for (int r : resultado) {
            total += r;
        }

        long[] inicio = new long[1];
        long[] fim = new long[1];
        clGetEventProfilingInfo(evento, CL_PROFILING_COMMAND_START, Sizeof.cl_ulong, Pointer.to(inicio), null);
        clGetEventProfilingInfo(evento, CL_PROFILING_COMMAND_END, Sizeof.cl_ulong, Pointer.to(fim), null);
        this.ultimoTempoKernelMs = (fim[0] - inicio[0]) / 1_000_000.0;

        clReleaseEvent(evento);
        clReleaseMemObject(memTexto);
        clReleaseMemObject(memPalavra);
        clReleaseMemObject(memResultado);

        return total;
    }

    public double getUltimoTempoKernelMs() {
        return ultimoTempoKernelMs;
    }

    public String getNomeDispositivo() {
        return nomeDispositivo;
    }

    public void fechar() {
        clReleaseKernel(kernel);
        clReleaseProgram(programa);
        clReleaseCommandQueue(fila);
        clReleaseContext(contexto);
    }
}