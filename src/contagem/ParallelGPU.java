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