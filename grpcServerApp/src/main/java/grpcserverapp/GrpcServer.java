package grpcserverapp;

// generic ServerApp for hosting grpcService

import io.grpc.ServerBuilder;

import java.io.IOException;

/**
 * Classe principal que arranca o servidor gRPC.
 * Comentários explicam cada passo do arranque e ciclo de vida.
 */

public class GrpcServer {

    // Porta padrão do servidor
    private static int svcPort = 8000;

    // main: cria, inicia o servidor e regista shutdown hook
    static void main(String[] args) throws InterruptedException, IOException {
        // Se o utilizador forneceu uma porta via argumentos, usa-a
        if (args.length > 0) svcPort = Integer.parseInt(args[0]);
        // Constrói o servidor gRPC na porta indicada
        io.grpc.Server svc = ServerBuilder.forPort(svcPort)
                // Adiciona o serviço implementado (NumbersServiceImpl)
                .addService(new NumbersServiceImpl())
                .build();
        // Inicia o servidor (liga socket)
        svc.start();
        System.out.println("Server started on port " + svcPort);
        // Adiciona um hook para encerrar o servidor de forma limpa quando a JVM terminar
        Runtime.getRuntime().addShutdownHook(new ShutdownHook(svc));
        // Aguarda até que o servidor termine (bloqueia a thread principal)
        svc.awaitTermination();
    }
}
