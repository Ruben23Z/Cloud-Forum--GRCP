package grpcforumserver;

import io.grpc.Server;
import io.grpc.ServerBuilder;

/**
 * Ponto de entrada (Entry Point) da aplicação servidora gRPC.
 * Responsável pela orquestração do ciclo de vida do servidor.
 */
// Comandos auxiliares para execução em ambiente VM / Local
// Servidor VM: java -jar 'grpcServerForum-1.0-jar-with-dependencies.jar'
// Cliente Local: java -jar grpcForumClient/target/grpcForumClient-1.0-jar-with-dependencies.jar 34.121.188.133 8000

public class GrpcForumServer {
    
    /**
     * Método principal que inicializa o servidor na porta especificada.
     */
    public static void main(String[] args) {
        System.out.println("=====================================================");
        System.out.println("   ISEL - Computação na Nuvem - gRPC Forum Server    ");
        System.out.println("=====================================================");
        
        try {
            // Definição do porto de escuta (Listening Port)
            int port = 8000;
            
            // Instanciação e configuração do servidor gRPC
            Server server = ServerBuilder.forPort(port)
                    .addService(new ForumServiceImpl()) // Registo do serviço implementado
                    .build()
                    .start(); // Inicialização do serviço

            System.out.println("[READY] Servidor Forum ativo e à escuta no porto: " + port);
            System.out.println("[INFO] Prima Ctrl+C para encerrar a execução de forma segura.");

            // Manutenção do processo em execução até ao sinal de terminação
            server.awaitTermination();
            
        } catch (Throwable t) {
            System.err.println("[CRITICAL ERROR] Falha catastrófica durante a inicialização do ecossistema gRPC:");
            t.printStackTrace();
        } finally {
            System.out.println("[INFO] Processo de encerramento do servidor concluído.");
        }
    }
}
