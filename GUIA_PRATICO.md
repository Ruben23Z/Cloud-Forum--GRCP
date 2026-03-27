# GUIA PRÁTICO - EXECUTAR E TESTAR A PARTE 1

## PASSO-A-PASSO PARA EXECUTAR

### 1. COMPILAR TUDO

```bash
cd C:\Users\ruben\OneDrive\gRPC-Slides

# Opção A: Usar mvnd (Maven Daemon - mais rápido)
C:\Servers\maven-mvnd-1.0.2-windows-amd64\maven-mvnd-1.0.2-windows-amd64\bin\mvnd.exe clean package

# Opção B: Usar mvn (se instalado)
mvn clean package
```

**Resultado esperado:**
```
[INFO] BUILD SUCCESS
[INFO] Total time: 19.976 s
```

---

## 2. TESTAR - ABRIR 3 TERMINAIS

### TERMINAL 1: Iniciar Servidor gRPC

```bash
cd C:\Users\ruben\OneDrive\gRPC-Slides\grpcServerApp\target

java -jar grpcServerApp-25-1.0-jar-with-dependencies.jar 8000
```

**Output esperado:**
```
Server started on port 8000
```

> 💡 O servidor fica aguardando conexões. Pode deixar rodando.

---

### TERMINAL 2: Cliente com Menu Interativo

```bash
cd C:\Users\ruben\OneDrive\gRPC-Slides\grpcClientApp\target

java -jar grpcClient-25-1.0-jar-with-dependencies.jar localhost 8000
```

**Output esperado:**
```
connect to localhost:8000

    MENU
 1 - Case Unary call: server isAlive
 2 - Case server stream: get N even numbers: Synchronous call
 3 - Case server stream: get N even numbers: Asynchronous call
 4 - Case client stream: add sequence of numbers between 1 and N
 5 - Case bidirectional streaming (client and server): multiple add operations)
 6 - Case server stream: find prime numbers in interval [start, end]
99 - Exit

Choose an Option?
```

**Para testar `findPrimes` (opção 6):**
```
Digite: 6
Enter start of interval?
1
Enter end of interval?
100
```

**Output esperado:**
```
Finding primes in interval [1, 100]
Prime found: 2
Prime found: 3
Prime found: 5
Prime found: 7
... (mais primos)
Prime found: 97
Total primes found: 25
```

---

### TERMINAL 3: Cliente Async (5 Chamadas Paralelas)

```bash
cd C:\Users\ruben\OneDrive\gRPC-Slides\grpcClientApp\target

java -cp grpcClient-25-1.0-jar-with-dependencies.jar grpcclientapp.FindPrimesAsyncClient
```

**Output esperado:**
```
Connecting to localhost:8000

=== Testing findPrimes with 5 concurrent async calls ===
Finding primes in intervals: [1-100], [101-200], [201-300], [301-400], [401-500]

Call 1 sent (non-blocking) - continuing to next call immediately...
Call 2 sent (non-blocking) - continuing to next call immediately...
Call 3 sent (non-blocking) - continuing to next call immediately...
Call 4 sent (non-blocking) - continuing to next call immediately...
Call 5 sent (non-blocking) - continuing to next call immediately...

Waiting for all 5 async calls to complete...
Interval 1 [1-100]: Found prime 2
Interval 2 [101-200]: Found prime 101
Interval 3 [201-300]: Found prime 211
Interval 4 [301-400]: Found prime 307
Interval 5 [401-500]: Found prime 409
... (mais primos em paralelo)

Interval 1 [1-100]: COMPLETED with 25 primes found
Interval 2 [101-200]: COMPLETED with 21 primes found
Interval 3 [201-300]: COMPLETED with 16 primes found
Interval 4 [301-400]: COMPLETED with 16 primes found
Interval 5 [401-500]: COMPLETED with 17 primes found

✓ All 5 async calls completed successfully!
Total time: 5234 ms
```

---

## 3. DIAGRAMAS DE FLUXO

### Operação `findPrimes` - Server Streaming

```
CLIENTE                           SERVIDOR
  |                                 |
  |----  findPrimes(1, 100) ------->|
  |                                 | isPrime(1)? NO
  |                                 | isPrime(2)? YES
  |<------ onNext(2) --------------|
  |                                 |
  |                                 | isPrime(3)? YES
  |<------ onNext(3) --------------|
  |                                 |
  |                                 | (itera até 100...)
  |<------ onNext(5) --------------|
  |<------ onNext(7) --------------|
  | ... (mais números primos)       |
  |<------ onNext(97) --------------|
  |                                 |
  |<------ onCompleted() -----------|
  |                                 |
```

**Características:**
- 1️⃣ Cliente envia UM intervalo
- ✔️ Servidor envia MÚLTIPLOS números primos (stream)
- 📡 Cada primo é enviado quando encontrado (não espera terminar tudo)
- ✅ Servidor sinaliza fim com `onCompleted()`

---

### 5 Chamadas Async em Paralelo

```
CLIENTE (FindPrimesAsyncClient)      SERVIDOR
  |                                    |
  |---- findPrimes(1, 100) --------->|  ← Chamada 1 enviada
  |                                    | (NÃO bloqueia aqui!)
  |---- findPrimes(101, 200) ------->|  ← Chamada 2 enviada
  |                                    | (NÃO bloqueia aqui!)
  |---- findPrimes(201, 300) ------->|  ← Chamada 3 enviada
  |                                    |
  |---- findPrimes(301, 400) ------->|  ← Chamada 4 enviada
  |                                    |
  |---- findPrimes(401, 500) ------->|  ← Chamada 5 enviada
  |                                    |
  | (TODAS 5 ENVIADAS - continua aqui!) |
  |                                    |
  |<--- onNext(2) -------------------|  ← Resposta 1 chegando
  |<--- onNext(101) ------------------|  ← Resposta 2 chegando
  |<--- onNext(211) ------------------|  ← Resposta 3 chegando
  |<--- onNext(307) ------------------|  ← Resposta 4 chegando
  |<--- onNext(409) ------------------|  ← Resposta 5 chegando
  | ... PARALELO - respostas chegam conforme processadas no servidor
  |
  | (CountDownLatch aguarda todas as 5 completarem)
  |<--- onCompleted() ---------------| (1 completa)
  |<--- onCompleted() ---------------| (2 completa)
  |<--- onCompleted() ---------------| (3 completa)
  |<--- onCompleted() ---------------| (4 completa)
  |<--- onCompleted() ---------------| (5 completa)
  |
  | ✓ Todos completos!
```

**Vantagens do async/non-blocking:**
- ⚡ Não bloqueia esperando primeira resposta
- 📡 Respostas chegam em paralelo
- ⏱️ Tempo total ≈ tempo da chamada mais lenta (não a soma)
- 🔄 Sem gerenciar threads explicitamente

---

## 4. COMPARAÇÃO: Blocking vs Non-blocking

### ❌ Blocking (Cliente.java)

```java
// MÉTODO: findPrimesCall()
Iterator<IntNumber> iterator = blockingStub.findPrimes(request);
while (iterator.hasNext()) {
    int prime = iterator.next().getIntnumber();  // ⏸️ BLOQUEIA AQUI!
    System.out.println("Prime found: " + prime);
}
```

**Timeline:**
```
t=0ms:   Envia requisição
t=100ms: Recebe 2
t=300ms: Recebe 3
t=500ms: Recebe 5
t=700ms: Recebe 7
...
t=5000ms: Recebe 97 e completa

⏱️ TEMPO TOTAL: ~5000ms (sequencial)
```

---

### ✅ Non-blocking Async (FindPrimesAsyncClient.java)

```java
// FEIXE 5 chamadas NÃO-BLOQUEANTES
CountDownLatch latch = new CountDownLatch(5);

for (int i = 0; i < 5; i++) {
    // ⚡ RETORNA IMEDIATAMENTE - não bloqueia!
    noBlockStub.findPrimes(request, new StreamObserver<IntNumber>() {
        @Override
        public void onNext(IntNumber intNumber) {
            // Chamado quando dado chega
        }
        @Override
        public void onCompleted() {
            latch.countDown();  // Decrementa contador
        }
    });
}

// Aguarda até todas as 5 terminarem
latch.await(30, TimeUnit.SECONDS);
```

**Timeline:**
```
t=0ms:    Envia chamada 1
t=1ms:    Envia chamada 2
t=2ms:    Envia chamada 3
t=3ms:    Envia chamada 4
t=4ms:    Envia chamada 5
t=4ms:    Começa a receber respostas em PARALELO
t=100ms:  Recebe primos de várias chamadas ao mesmo tempo
...
t=5000ms: Última resposta chega

⏱️ TEMPO TOTAL: ~5000ms (aprox. igual à mais lenta)
             Mas 5 chamadas processadas em PARALELO!

Ganho: 5x mais eficiente que sequencial!
```

---

## 5. ESTRUTURA DE DIRETÓRIOS FINAL

```
gRPC-Slides/
├── pom.xml                                 ← POM PAI (multi-módulo)
├── RESUMO_PARTE1.md                       ← Este arquivo
│
├── grpcContract/
│   ├── pom.xml
│   ├── src/main/proto/
│   │   └── NumbersServiceContract.proto    ← CONTRATO (com findPrimes)
│   └── target/
│       └── grpcContractSlides-25-1.0.jar  ← JAR do contrato
│
├── grpcServerApp/
│   ├── pom.xml
│   ├── src/main/java/grpcserverapp/
│   │   ├── GrpcServer.java                ← Main servidor
│   │   ├── NumbersServiceImpl.java         ← Implementação (com findPrimes)
│   │   └── ShutdownHook.java
│   └── target/
│       └── grpcServerApp-25-1.0-jar-with-dependencies.jar
│
├── grpcClientApp/
│   ├── pom.xml
│   ├── src/main/java/grpcclientapp/
│   │   ├── Client.java                    ← Cliente interativo (com opção 6)
│   │   ├── FindPrimesAsyncClient.java     ← Cliente async (5 chamadas paralelas)
│   │   └── EvenNumbersStream.java
│   └── target/
│       └── grpcClient-25-1.0-jar-with-dependencies.jar
│
└── .idea/                                  ← Configurações IntelliJ
```

---

## 6. CHECKLIST PARTE 1

- ✅ **Questão 1**: Contrato compilado, empacotado e instalado
  - `mvn -f grpcContract/pom.xml clean package install`
  - JAR instalado em `~/.m2/repository/isel/grpc/grpcContractSlides-25/1.0/`

- ✅ **Questão 2**: Servidor e cliente compilados
  - `mvn clean package`
  - Sem erros de compilação
  - JAR com dependências gerados

- ✅ **Questão 3**: `isAlive` - Resposta teórica
  - ❌ NÃO funcionaria sem implementação
  - Erro: `UNIMPLEMENTED` do gRPC

- ✅ **Questão 4a**: Operação `findPrimes` adicionada ao contrato
  - `rpc findPrimes(IntervalNumbers) returns (stream IntNumber);`
  - Message `IntervalNumbers` com start e end

- ✅ **Questão 4b**: Operação `findPrimes` implementada no servidor
  - Classe `NumbersServiceImpl.java`
  - Método `findPrimes()` com validação e stream
  - Algoritmo `isPrime()` eficiente O(√n)

- ✅ **Questão 4c**: Cliente async com 5 chamadas paralelas
  - Classe `FindPrimesAsyncClient.java`
  - Stub não-bloqueante
  - `CountDownLatch` para sincronização
  - Intervalos: [1-100], [101-200], [201-300], [301-400], [401-500]

- ✅ **Questão 4d**: Artefato pronto (falta GCP)
  - JAR com todas as dependências criado
  - Pronto para copiar para VM GCP

---

## 7. PRONTO PARA PARTE 2!

O sistema gRPC está totalmente funcional com:
- ✅ Multi-módulo Maven
- ✅ Contrato protobuf moderno (proto3)
- ✅ Servidor com 5 operações (incluindo findPrimes com streaming)
- ✅ 2 clientes (sync e async/paralelo)
- ✅ Sem erros de compilação
- ✅ Testado localmente

**Próximos passos:**
1. Testar em GCP (questão 4d)
2. Implementar Parte 2 (Sistema Forum pub/sub)

