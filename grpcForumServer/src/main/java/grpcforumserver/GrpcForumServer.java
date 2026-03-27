package grpcforumserver;

import io.grpc.Server;
import io.grpc.ServerBuilder;

public class GrpcForumServer {
    public static void main(String[] args) throws Exception {
        int port = 8000;
        Server server = ServerBuilder.forPort(port)
                .addService(new ForumServiceImpl()) // aqui vais criar a implementação do serviço
                .build()
                .start();

        System.out.println("Server started, listening on " + port);

        server.awaitTermination(); // mantém o servidor a correr
    }
}