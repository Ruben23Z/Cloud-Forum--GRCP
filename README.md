# gRPC Forum — Distributed Real-Time Messaging Platform

> A distributed forum system built on asynchronous communication, using gRPC to explore streaming patterns and cloud infrastructure integration.

---

## Context

Developed for the **Cloud Computing** course in the Computer Engineering and Multimedia degree at **ISEL — Instituto Superior de Engenharia de Lisboa**.

The core challenge was designing a distributed communication system supporting multiple concurrent users with real-time message delivery and cloud storage integration. Using gRPC as the communication protocol allowed exploring alternatives to conventional REST, particularly around bidirectional streams and strongly-typed service contracts defined via Protocol Buffers.

---

## Features

- **Real-time topic subscriptions** — users subscribe to topics and receive messages instantly via a persistent server-side stream
- **Message broadcasting** — any active subscriber can publish messages to all other members of a topic
- **Dynamic topic management** — the server creates topics on demand and exposes a listing at any time
- **Controlled unsubscription** — users can leave a topic gracefully, with clean stream teardown
- **File sharing via Google Cloud Storage** — messages can reference cloud-stored files, automatically downloaded by the receiving client
- **Per-topic access control** — only users with an active subscription to a topic can publish to it

---

## Technologies

- **Java 25**
- **gRPC** — Google Remote Procedure Call
- **Protocol Buffers (proto3)**
- **Google Cloud Storage SDK**
- **Maven** — dependency management and build

---

## Architecture

Three independent Maven modules:

| Module | Responsibility |
|---|---|
| `grpcContract` | Defines the service contract in Protobuf and generates Java stubs |
| `grpcForumServer` | Implements server logic and manages subscription state |
| `grpcForumClient` | CLI interface for user interaction |

---

## What I Learned

- **Asynchronous communication** — concrete implementation of server-side streams and observer lifecycle management in a multi-client environment
- **Thread-safe concurrency** — using `ConcurrentHashMap` to manage shared state without race conditions
- **Cloud integration** — functional connection to Google Cloud Storage for binary file transfer of arbitrary size
- **API contract design** — Protocol Buffers as a strongly-typed, efficient alternative to JSON/REST for inter-service communication
- **Resilience and error handling** — managing network failures, abrupt client disconnections, and error propagation with semantically correct gRPC status codes
