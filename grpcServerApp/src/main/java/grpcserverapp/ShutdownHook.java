package grpcserverapp;

/**
 * ShutdownHook usado para encerrar o servidor gRPC de forma ordenada quando a JVM
 * recebe um sinal de terminação (SIGINT, SIGTERM) ou quando o processo termina.
 * Comentários explicam cada passo no run().
 */
public class ShutdownHook extends Thread {
    // Referência para o servidor gRPC que será encerrado
    io.grpc.Server svc;

    // Construtor recebe o servidor a encerrar
    public ShutdownHook(io.grpc.Server svc) {
        this.svc = svc;
    }

    // run: executado quando a JVM inicia o shutdown hook
    @Override
    public void run() {
        // Mensagem de erro para indicar que está a iniciar o encerramento
        System.err.println("*shutdown gRPC server, because JVM is shutting down");
        try {
            // Inicia o encerramento ordenado: aceita terminar chamadas em curso, rejeita novas
            svc.shutdown();
            // Aguarda até que o servidor se tenha terminado completamente
            svc.awaitTermination();
        } catch (InterruptedException e) {
            // Se a espera for interrompida, regista o erro
            e.printStackTrace(System.err);
        }
        // Confirmação final de encerramento
        System.err.println("*** server shut down");
    }
}
