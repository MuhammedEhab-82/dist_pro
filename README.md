# Distributed SHA-256 Hash Cracker

A university project that explores how a **brute-force SHA-256 search** can be split across
several computers and an optional Android phone.

The system receives a target SHA-256 hash, a character set, and a password length. It builds
the full search space, splits it into chunks, and hands those chunks to connected workers.
Each worker hashes candidate strings locally and reports back when it finds a match or
finishes its chunk.

> **Current status: skeleton only.**
> This repository currently contains folders, empty Java files (package declarations and
> comments only), a Maven configuration, and documentation. No TCP server, REST endpoint,
> heartbeat logic, hashing, or chunk distribution has been implemented yet. Commands marked
> **planned** are examples of how the project is expected to be used later.

---

## Table of Contents

1. [Project Description](#1-project-description)
2. [Project Goals](#2-project-goals)
3. [System Architecture](#3-system-architecture)
4. [Main Components](#4-main-components)
5. [Project Folder Structure](#5-project-folder-structure)
6. [Packages and Classes](#6-packages-and-classes)
7. [Communication Message Types](#7-communication-message-types)
8. [Coordinator and PC Worker Workflow](#8-coordinator-and-pc-worker-workflow)
9. [Coordinator and Mobile Worker Workflow](#9-coordinator-and-mobile-worker-workflow)
10. [TCP versus HTTP REST API](#10-tcp-versus-http-rest-api)
11. [Worker Failure Detection and Chunk Reassignment](#11-worker-failure-detection-and-chunk-reassignment)
12. [Global ABORT Workflow](#12-global-abort-workflow)
13. [Technologies Used](#13-technologies-used)
14. [Planned Execution Workflow](#14-planned-execution-workflow)
15. [Development Roadmap](#15-development-roadmap)
16. [Team Workflow and Ground Rules](#16-team-workflow-and-ground-rules)

---

## 1. Project Description

SHA-256 is a one-way hash function: given an input string, it produces a fixed 256-bit
value, and recovering the input from the hash is impractical in general. This project does
not attack real cryptography. It demonstrates a **bounded brute-force search**: the team
knows the character set and the maximum password length, so the search space is finite.

Example: with lowercase letters and a length of 5, the search space is
`26^5 = 11,881,376` candidates. One computer can check that quickly; larger spaces need more
CPU time. The project distributes the work:

- The **Coordinator** owns the search state and divides the space.
- **PC Workers** check chunks on separate physical computers.
- An optional **Flutter Android app** joins through an HTTP API.

The goal is not to build a production password cracker. The goal is to practise distributed
systems: sockets, APIs, concurrency, task partitioning, progress tracking, failure handling,
and a clean separation of responsibilities.

### Scope and ethics

Use this project only with hashes you created yourself or are authorised to test. It is a
coursework exercise in distributed computing, not a tool for attacking other people's
systems.

---

## 2. Project Goals

1. **Distribute a large search space** across multiple machines instead of one CPU.
2. **Use multithreading** inside each worker to keep all available CPU cores busy.
3. **Provide a clear Coordinator** that is the single source of truth for chunks, workers,
   progress, results, and cancellation.
4. **Support two transports**: raw TCP for Java PC Workers and HTTP REST for the Flutter
   Mobile Worker.
5. **Survive worker failures** by detecting missed heartbeats and reassigning unfinished
   chunks.
6. **Stop the whole system quickly** when a match is found or the user cancels.
7. **Keep the design understandable** for a student team: small classes, clear packages, no
   unnecessary frameworks.
8. **Allow parallel development**: each package can be implemented by a different team
   member against the documented interfaces.

### Non-goals

- Cracking real-world passwords or defeating security controls.
- Handling huge hashcat-style rule sets, masks, or GPU acceleration.
- Internet-scale deployment, authentication, or cloud orchestration.
- A production-grade UI. The Coordinator is a console application; the mobile app is a
  simple status/control screen.

---

## 3. System Architecture

```text
                        +-------------------------------------------+
                        |              Coordinator                  |
                        |                                           |
                        |  SearchConfig  +  ChunkManager            |
                        |  Worker registry + progress + result      |
                        |  HeartbeatManager (failure detection)     |
                        |                                           |
                        |  +----------------+  +-----------------+  |
                        |  |  TCP Server    |  |    Web API      |  |
                        |  |  (port 5000)   |  |  (port 8080)    |  |
                        |  +-------+--------+  +--------+--------+  |
                        +----------|--------------------|-----------+
                                   |                    |
                    TCP + messages |                    | HTTP REST + JSON
                                   |                    |
                 +-----------------+---+            +---+------------------+
                 |                     |            |                      |
        +--------v--------+   +--------v--------+   |   +------------------v--+
        |   PC Worker 1   |   |   PC Worker 2   |   |   | Flutter Mobile      |
        |  Java 17        |   |  Java 17        |   |   | Worker (Android)    |
        |  multithreaded  |   |  multithreaded  |   |   | Dart, HTTP client   |
        +-----------------+   +-----------------+   |   +---------------------+
                                                    |
                                             (optional worker,
                                              not a web server)
```

Key rule: **the Coordinator decides**. Workers execute chunks and report facts. The
Coordinator decides which chunk goes where, whether a result is accepted, and when to abort.
`HeartbeatManager` detects problems and tells the Coordinator, but it does not assign work
itself.

---

## 4. Main Components

### 4.1 Coordinator

The main controller and the only component that knows the global state.

Responsibilities:

- Accept the target SHA-256 hash, character set, and password length.
- Calculate the total search space.
- Divide the search space into smaller chunks.
- Assign chunks to connected workers.
- Track worker status and task progress.
- Receive results from workers.
- Broadcast an `ABORT` command when a result is found or the search is cancelled.
- Ask `HeartbeatManager` for worker health information and act on it.
- Reassign unfinished chunks after a failure (the decision stays in the Coordinator).

The Coordinator is not a worker. It should not spend its time hashing candidates; it
coordinates.

### 4.2 PC Workers

Independent Java applications running on different physical computers.

Responsibilities:

- Connect to the Coordinator through TCP.
- Register themselves as workers.
- Receive assigned chunks.
- Execute SHA-256 checking using Java multithreading.
- Utilise available CPU cores.
- Report task completion and results.
- Send periodic heartbeat messages.
- Stop execution when an `ABORT` command is received.

A PC Worker can be started on the same computer as the Coordinator for testing, but the
real demonstration uses separate machines on the same local network.

### 4.3 Connections

Responsible for communication between the Coordinator and workers. Two transports exist:

1. **TCP** for Java PC Workers (`connections` package).
2. **HTTP REST API** for the Flutter Mobile Worker (`connections.web` package).

The connection layer moves messages; it does not decide what the messages mean. Business
decisions belong to the Coordinator and, for local work, to the worker.

### 4.4 Reliability

Responsible for fault tolerance.

Responsibilities:

- Monitor worker heartbeats.
- Detect disconnected or unresponsive workers.
- Notify the Coordinator about worker failures.
- Identify unfinished chunks (with help from the Coordinator's chunk state).
- Support global cancellation when a result is found.

Reassignment is a Coordinator decision. `HeartbeatManager` reports "worker X is dead" and
"these chunks were assigned to X"; the Coordinator then chooses what to do.

> There is deliberately **no `WorkerMonitor` class**. Monitoring lives in
> `HeartbeatManager` to keep the design small.

### 4.5 Mobile Worker (optional)

An independent Flutter Android application that lets a phone participate as an extra worker.

- It is a **separate Flutter project** in `mobile-worker/`.
- The Java Coordinator hosts the Web API.
- The app connects over HTTP REST (JSON).
- It registers as a worker, receives chunks, processes them in Dart, and reports results or
  completion.
- It shows connection status and task progress.
- **It is not a web server.** It only makes HTTP requests to the Coordinator.

See [`mobile-worker/README.md`](mobile-worker/README.md) for the mobile-specific plan.

---

## 5. Project Folder Structure

```text
DistributedHashCracker/
│
├── pom.xml
├── README.md
│
├── src/
│   ├── main/
│   │   └── java/
│   │       └── project/
│   │           │
│   │           ├── Main.java
│   │           │
│   │           ├── core/
│   │           │   ├── Message.java
│   │           │   ├── MessageType.java
│   │           │   ├── WorkerInfo.java
│   │           │   ├── SearchConfig.java
│   │           │   └── Constants.java
│   │           │
│   │           ├── coordinator/
│   │           │   ├── Coordinator.java
│   │           │   ├── Chunk.java
│   │           │   └── ChunkManager.java
│   │           │
│   │           ├── worker/
│   │           │   ├── Worker.java
│   │           │   ├── HashCracker.java
│   │           │   └── WorkerTask.java
│   │           │
│   │           ├── connections/
│   │           │   ├── TCPServer.java
│   │           │   ├── TCPClient.java
│   │           │   ├── ConnectionHandler.java
│   │           │   │
│   │           │   └── web/
│   │           │       ├── WebServer.java
│   │           │       ├── MobileAPI.java
│   │           │       └── MobileConnectionHandler.java
│   │           │
│   │           └── reliability/
│   │               └── HeartbeatManager.java
│   │
│   └── test/
│       └── java/
│           └── project/
│
└── mobile-worker/
    └── README.md
```

All Java files currently contain only a `package` declaration and a class-level comment.
They are placeholders for the implementation phases.

---

## 6. Packages and Classes

### `project` (root)

| File | Intended role |
|------|---------------|
| `Main.java` | Application entry point. Will read command-line arguments and start either the Coordinator or a PC Worker. It should stay thin: parse arguments, build the right component, start it. |

### `project.core` — shared models and constants

| File | Intended role |
|------|---------------|
| `Message.java` | The common message envelope exchanged between the Coordinator and workers: type, worker ID, chunk ID, payload, status. The exact fields are a team decision. |
| `MessageType.java` | The allowed message kinds: `REGISTER`, `REGISTERED`, `CHUNK`, `RESULT`, `HEARTBEAT`, `ABORT`, `COMPLETED`, `ERROR`. |
| `WorkerInfo.java` | What the Coordinator knows about a worker: ID, name/address, connection type, status, last heartbeat, current chunk, completed work count. |
| `SearchConfig.java` | The search parameters: target hash, character set, password length, total search space, chunk size. |
| `Constants.java` | Shared fixed values such as default TCP port, default API port, heartbeat interval, and timeout. No logic. |

### `project.coordinator` — search management

| File | Intended role |
|------|---------------|
| `Coordinator.java` | Owns the global search: validates configuration, asks `ChunkManager` for work, assigns chunks, tracks progress, accepts results, triggers abort, and requests reassignment after failures. |
| `Chunk.java` | One unit of work: chunk ID, start index, end index (or equivalent range representation), state (pending, assigned, completed), assigned worker, and result if found. |
| `ChunkManager.java` | Creates chunks from the search space and maintains their states. Provides the next available chunk and reports unfinished chunks for a failed worker. It does not perform network I/O. |

### `project.worker` — PC worker and local hashing

| File | Intended role |
|------|---------------|
| `Worker.java` | PC Worker entry logic: connect to the Coordinator, register, request/receive chunks, send heartbeats, report results, and honour `ABORT`. |
| `HashCracker.java` | The local SHA-256 brute-force engine. Generates candidates for a chunk and compares hashes. Intended to use a thread pool sized to the available CPU cores. |
| `WorkerTask.java` | A runnable unit of local work: check a sub-range of a chunk and report progress/result back to `Worker` or `HashCracker`. Keeps threading details out of the network code. |

### `project.connections` — TCP transport for PC workers

| File | Intended role |
|------|---------------|
| `TCPServer.java` | Listens on the Coordinator side, accepts worker sockets, and hands each socket to a `ConnectionHandler`. |
| `TCPClient.java` | Runs on the PC Worker side: opens the socket, sends messages, receives messages, and reconnects or fails cleanly. |
| `ConnectionHandler.java` | Handles one connected PC worker on the Coordinator side: reads messages, forwards them to the Coordinator, and writes replies. One instance per connection. |

### `project.connections.web` — HTTP API for the Mobile Worker

| File | Intended role |
|------|---------------|
| `WebServer.java` | Starts and stops the HTTP server on the Coordinator. It is the hosting layer only. |
| `MobileAPI.java` | Defines the REST endpoints used by the Flutter app (register, get chunk, report result, heartbeat, status, leave). Validates requests and delegates to the Coordinator. |
| `MobileConnectionHandler.java` | Adapts HTTP requests/responses to the same Coordinator operations used by TCP workers, so the mobile device is treated as a normal worker. |

### `project.reliability` — fault tolerance

| File | Intended role |
|------|---------------|
| `HeartbeatManager.java` | Records heartbeats, checks for timeouts, marks workers as failed, and notifies the Coordinator. Also supports global cancellation notifications. It detects and reports; the Coordinator decides and reassigns. |

### `src/test/java/project`

Reserved for unit and integration tests. No tests have been written yet. Suggested first
tests: candidate generation, chunk boundaries, hash comparison, heartbeat timeout logic, and
API request validation.

### `mobile-worker`

Reserved for the separate Flutter application. Only a README exists at this stage. No
Flutter code or configuration has been generated.

---

## 7. Communication Message Types

These message types are part of the architecture and are documented here only. They are not
implemented yet. The same logical message types can be carried over TCP or represented as
JSON fields in the HTTP API.

| Message | Direction | Purpose |
|---------|-----------|---------|
| `REGISTER` | Worker → Coordinator | A worker announces itself and its capabilities (name, platform, core count, connection type). |
| `REGISTERED` | Coordinator → Worker | Registration accepted; contains the assigned worker ID and current search parameters if available. |
| `CHUNK` | Coordinator → Worker | Assigns a chunk: chunk ID plus the range or candidate prefix to search. |
| `RESULT` | Worker → Coordinator | Reports either a found plaintext for the target hash or the completion of an assigned chunk (depending on the final message design). |
| `HEARTBEAT` | Worker → Coordinator | "I am still alive." Sent periodically while connected and working. |
| `ABORT` | Coordinator → Worker | Stop current work immediately. Sent when a result is found or the user cancels. |
| `COMPLETED` | Worker → Coordinator | The assigned chunk was searched fully with no match. |
| `ERROR` | Both directions | A problem occurred: invalid message, unsupported request, internal failure, or a rejected task. |

Design notes for the team:

- Decide early whether `RESULT` and `COMPLETED` are separate messages or one message with a
  status field. The table above keeps both names because the project brief requires them.
- Every message should carry a worker ID and, where relevant, a chunk ID so late or duplicate
  messages can be ignored safely.
- The Coordinator should accept the **first valid match** and ignore later duplicates.
- Message framing over TCP must be defined (for example, one JSON object per line) before
  implementation starts.

---

## 8. Coordinator and PC Worker Workflow

```text
PC Worker                              Coordinator
    |                                       |
    |-------- TCP connect ----------------->|
    |-------- REGISTER -------------------->|
    |<------- REGISTERED (worker ID) -------|
    |                                       |
    |<------- CHUNK (range) ----------------|
    |                                       |
    |  local multithreaded SHA-256 search   |
    |                                       |
    |-------- HEARTBEAT ------------------->|  (repeated)
    |-------- COMPLETED / RESULT ---------->|
    |<------- CHUNK (next range) -----------|
    |              ...                      |
    |                                       |
    |<------- ABORT ------------------------|  (match found or cancel)
    |-------- acknowledge / close --------->|
```

Step by step:

1. The Coordinator starts its TCP server and waits for connections.
2. A PC Worker starts and opens a TCP connection to the Coordinator's IP and port.
3. The worker sends `REGISTER` with its name and capabilities.
4. The Coordinator creates a `WorkerInfo` entry and replies with `REGISTERED` and a worker ID.
5. The Coordinator asks `ChunkManager` for a pending chunk and sends it as `CHUNK`.
6. The worker splits the chunk into smaller local tasks and hashes candidates in parallel.
7. While working, the worker sends `HEARTBEAT` messages at a fixed interval.
8. When the chunk is exhausted, the worker sends `COMPLETED` and asks for more work (or the
   Coordinator pushes the next chunk).
9. If the worker finds the plaintext, it sends `RESULT` immediately.
10. The Coordinator validates the result, stops distributing work, and broadcasts `ABORT`.
11. Workers stop, close cleanly, and the Coordinator prints the final summary.

Important: progress inside a chunk is local. The Coordinator only needs to know that a chunk
is assigned, completed, or lost. If finer progress is desired, the team can add periodic
progress messages, but that is optional and adds complexity.

---

## 9. Coordinator and Mobile Worker Workflow

The mobile app uses HTTP instead of TCP, but it is still a worker from the Coordinator's point
of view.

```text
Flutter App (Android)                  Coordinator Web API
    |                                       |
    |  user enters IP + API port            |
    |-------- POST /register -------------->|
    |<------- worker ID + config -----------|
    |                                       |
    |-------- GET next chunk -------------->|
    |<------- chunk / no work / abort ------|
    |                                       |
    |  Dart SHA-256 search                  |
    |                                       |
    |-------- POST heartbeat -------------->|  (repeated)
    |-------- POST result/completed ------->|
    |<------- next chunk / abort -----------|
```

Required workflow (from the project brief):

1. Start the Java Coordinator on the main computer.
2. The Coordinator starts its TCP server and Web API.
3. PC Workers connect through TCP.
4. The user opens the Flutter Mobile Worker application.
5. The user enters the Coordinator IP address and API port.
6. The user presses **Connect**.
7. The mobile application registers itself through the Web API.
8. The Coordinator recognises the mobile device as an additional worker.
9. The Coordinator assigns tasks to the mobile device.
10. The mobile device processes the assigned tasks and reports progress or results.
11. The mobile device receives cancellation instructions when the search is stopped.

Design rules:

- The phone **pulls** work with HTTP requests; the Coordinator does not need to push to a
  phone that may be asleep or offline.
- The phone sends heartbeats while the app is in the foreground. Android may suspend
  background apps, so the team should not promise 24/7 mobile participation.
- The Coordinator stores mobile workers in the same worker registry as PC workers, with a
  `connectionType` field (`TCP` or `HTTP`).
- `MobileConnectionHandler` translates HTTP calls into the same Coordinator operations used
  by `ConnectionHandler`, preventing duplicate task-management logic.
- The app is not a server and must not listen for inbound connections.

A proposed endpoint list is documented in
[`mobile-worker/README.md`](mobile-worker/README.md#5-planned-http-api-contract-documentation-only).
The final contract must be agreed with the Java team before implementation.

---

## 10. TCP versus HTTP REST API

Both transports carry the same logical messages. The difference is how the connection is
managed and who can start a conversation.

| Aspect | TCP (PC Workers) | HTTP REST (Mobile Worker) |
|--------|------------------|---------------------------|
| Used by | Java PC Workers | Flutter Android app |
| Connection | Long-lived socket | Request/response, repeated requests |
| Direction | Bidirectional; Coordinator can push `CHUNK`/`ABORT` | Client-initiated; phone polls or requests work |
| Message format | Team-defined framing (for example, JSON per line) | JSON over standard HTTP methods |
| Failure detection | Socket close plus missed heartbeats | Missed heartbeat requests plus request errors |
| Complexity | Higher: framing, partial reads, reconnect | Lower: standard request/response |
| Best for | Machines that stay connected and need immediate abort | Phones that may sleep or lose connectivity |

Why use both?

- TCP is a natural fit for long-running Java workers: low overhead, full-duplex, and the
  Coordinator can push an abort immediately.
- HTTP is the practical choice for Android: it works with standard Flutter libraries, is easy
  to debug, and tolerates intermittent connectivity.
- Using both demonstrates a real distributed-system trade-off without adding a framework.

What not to do:

- Do not run a web server inside the Flutter app.
- Do not make PC workers poll HTTP if TCP already fits.
- Do not duplicate the Coordinator's task logic in two places. Both transports must call the
  same Coordinator operations.

---

## 11. Worker Failure Detection and Chunk Reassignment

### Detection

1. Each worker sends a `HEARTBEAT` at a fixed interval (for example, every 3 seconds).
2. `HeartbeatManager` records the last heartbeat time per worker.
3. A scheduled check marks a worker as `SUSPECT` after a short grace period and `FAILED`
   after a longer timeout (for example, 10 seconds).
4. A closed TCP socket or repeated HTTP errors can trigger the same path immediately.
5. `HeartbeatManager` notifies the Coordinator with the worker ID and its assigned chunks.

### Reassignment (Coordinator decision)

```text
HeartbeatManager ---> Coordinator: "worker 7 timed out; chunk 42 was assigned to it"
Coordinator ---> ChunkManager: "mark chunk 42 as pending again"
Coordinator ---> available worker: CHUNK 42 (same range)
Coordinator ---> registry: mark worker 7 as FAILED / remove it
```

Rules:

- Only the Coordinator changes chunk ownership.
- A chunk is reassigned only if it is not already completed and no valid result exists.
- If a result arrives late from a worker that was declared failed, the Coordinator still
  validates it; a valid match is a valid match.
- Reassignment must be idempotent: if two workers end up with the same chunk, the first valid
  result wins and the duplicate is ignored.
- The Coordinator should cap retries per chunk to avoid an infinite loop caused by a broken
  chunk definition.

### Mobile-specific notes

- A phone that goes to the background may miss heartbeats. The Coordinator should treat it
  like any other failed worker and reassign its unfinished chunk.
- When the app returns, it can register again and receive new work. It does not need to resume
  the exact old chunk.

---

## 12. Global ABORT Workflow

A global abort happens when:

- a worker reports a valid plaintext for the target hash, or
- the user stops the Coordinator, or
- the search space is exhausted (a normal completion, but workers still need to stop).

```text
Worker A ---> Coordinator: RESULT (plaintext found)
Coordinator:
  1. Validate the candidate by hashing it and comparing with the target.
  2. Mark the search as FINISHED / ABORTED.
  3. Stop handing out new chunks.
  4. Broadcast ABORT to every connected worker (TCP push, HTTP status flag).
  5. Ask HeartbeatManager to stop monitoring / cancel timers.
  6. Print or store the final result and summary.
Workers:
  7. Stop local threads as soon as possible.
  8. Acknowledge and close cleanly (or let the Coordinator close the socket).
```

Important details:

- **Validate before broadcasting.** Do not abort the whole system because of a malformed or
  malicious result message.
- **Idempotence.** Multiple workers may find the same answer at nearly the same time. The
  first valid result wins; later ones are logged and ignored.
- **Interruptible work.** Worker threads must check a cancellation flag regularly. A thread
  that only checks after finishing a huge range will make abort slow.
- **HTTP cancellation.** The mobile app learns about cancellation on its next request (for
  example, a status field or a dedicated status endpoint). This is inherently slower than a
  TCP push, and that is acceptable.
- **Clean shutdown.** Close sockets, stop thread pools, and stop the HTTP server so the
  process can exit.

---

## 13. Technologies Used

| Technology | Role in the project |
|------------|---------------------|
| **Java 17** | Main language for the Coordinator and PC Workers. |
| **Maven** | Build and dependency management for the Java project. |
| **TCP Sockets** | Long-lived communication between the Coordinator and PC Workers. |
| **HTTP REST API** | Communication between the Coordinator and the Flutter Mobile Worker. |
| **Multithreading** | Parallel SHA-256 checking inside each PC Worker and the mobile app. |
| **SHA-256** | Hash algorithm used for the target and candidate comparison (`MessageDigest` in Java, `crypto` in Dart). |
| **Flutter and Dart** | Optional Android Mobile Worker application. |

No Spring Boot, no application server, and no external framework are required. The Java HTTP
API should use the standard JDK HTTP server (`com.sun.net.httpserver`) or a small agreed
library. Keeping dependencies near zero is intentional for a university project.

---

## 14. Planned Execution Workflow

> **These commands are planned examples, not working commands yet.** The application code
> does not exist, so running them now will not start a search. They document the intended
> developer experience and may change during implementation.

### 14.1 Build the Java project

Planned:

```bash
mvn clean package
```

This should compile the skeleton today, but it will not produce a usable application until
the implementation phases are complete.

### 14.2 Start the Coordinator

Planned example:

```bash
java -cp target/classes project.Main \
  --mode coordinator \
  --hash <target-sha256-hex> \
  --charset abcdefghijklmnopqrstuvwxyz \
  --length 5 \
  --tcp-port 5000 \
  --api-port 8080
```

Expected later behaviour: the Coordinator prints the search space size, starts the TCP server
and Web API, waits for workers, assigns chunks, and prints progress.

### 14.3 Start PC Workers on separate computers

On each worker computer (same local network), planned example:

```bash
java -cp target/classes project.Main \
  --mode worker \
  --coordinator 192.168.1.10 \
  --port 5000 \
  --threads 8
```

Expected later behaviour: the worker registers, receives chunks, uses its CPU cores, sends
heartbeats, and reports results.

Practical notes for the demo:

- Use the Coordinator computer's LAN IP address, not `localhost`, for other machines.
- Allow the TCP and API ports through the firewall on the Coordinator computer.
- Start with a small search space to verify the pipeline before a large run.

### 14.4 Run the Flutter Mobile Worker

Planned example, from `mobile-worker/` after the Flutter project is generated:

```bash
flutter pub get
flutter run
```

Then, in the app:

1. Enter the Coordinator's LAN IP address.
2. Enter the API port (for example, `8080`).
3. Press **Connect**.
4. Watch the registration, assigned chunk, and progress status.
5. Stop the search from the Coordinator and confirm the app receives the cancellation.

The phone must be on the same network as the Coordinator. The app is a client; it never hosts
a server.

### 14.5 Expected end-to-end demo

1. Start the Coordinator with a known target hash.
2. Start two PC Workers on different computers.
3. Connect the Android app.
4. Observe chunks being distributed and progress increasing.
5. Disconnect one PC Worker mid-run and confirm its chunk is reassigned.
6. Let the search find the plaintext and confirm every worker receives `ABORT`.
7. Show the final plaintext and summary in the Coordinator console.

---

## 15. Development Roadmap

The phases are ordered so each one can be tested before the next begins. Teams can work in
parallel where dependencies allow.

### Phase 0 — Skeleton and documentation (current)

- Create Maven project, packages, placeholder classes, README.
- Agree on message format, ports, chunk representation, and API contract.
- Define "definition of done" for each phase.

### Phase 1 — Core models and local hashing

- Implement `SearchConfig`, `Chunk`, `WorkerInfo`, `Message`, `MessageType`, `Constants`.
- Implement `HashCracker` with SHA-256 candidate generation and comparison.
- Write unit tests for candidate ranges, hash matching, and boundary cases.
- No networking yet: prove the hashing engine locally.

### Phase 2 — Chunk management

- Implement `ChunkManager`: create chunks, hand out pending work, mark completed, requeue.
- Test search-space arithmetic and chunk boundaries, including the final partial chunk.
- Keep it independent of sockets and HTTP.

### Phase 3 — TCP communication

- Implement `TCPServer`, `TCPClient`, and `ConnectionHandler`.
- Define framing and a minimal JSON or line-based message format.
- Test one Coordinator and one local worker end to end.

### Phase 4 — Coordinator orchestration

- Implement `Coordinator`: registration, assignment, progress, result validation, abort.
- Integrate `ChunkManager`.
- Test with multiple local workers and a small search space.

### Phase 5 — Reliability

- Implement `HeartbeatManager`: record heartbeats, detect timeouts, notify Coordinator.
- Implement Coordinator-side reassignment and retry limits.
- Test by killing a worker process mid-chunk.
- Verify global abort stops all workers.

### Phase 6 — Web API

- Implement `WebServer`, `MobileAPI`, `MobileConnectionHandler`.
- Reuse the Coordinator operations from Phase 4; do not duplicate task logic.
- Test endpoints with `curl` or an API client before building the app.

### Phase 7 — Flutter Mobile Worker

- Generate the Flutter project inside `mobile-worker/`.
- Build connection, status, and progress screens.
- Implement HTTP registration, chunk processing, heartbeats, and cancellation handling.
- Test on a physical Android phone on the same LAN.

### Phase 8 — Integration, hardening, and demo

- Run PC Workers and the phone together.
- Test failure, reconnection, duplicate results, and cancellation.
- Improve logging and console summaries.
- Measure throughput and document results for the report.
- Prepare the final demonstration script.

### Suggested ownership

| Area | Suggested owner |
|------|-----------------|
| Core models, hashing engine | Worker/algorithm sub-team |
| Coordinator and chunk management | Coordinator sub-team |
| TCP layer | Networking sub-team |
| Heartbeat and reassignment | Reliability sub-team |
| Web API and Flutter app | Mobile/API sub-team |
| Documentation and integration | Rotating or project lead |

---

## 16. Team Workflow and Ground Rules

1. **One source of truth.** Only the Coordinator changes global state. Workers report facts.
2. **Small classes.** If a class starts doing networking, hashing, and UI, split it.
3. **No premature frameworks.** Standard JDK first. Add a library only when the team agrees.
4. **Define the protocol before coding both sides.** Write down message fields and examples.
5. **Test locally before using multiple machines.** A single-computer run should work first.
6. **Never commit generated build output.** `target/`, IDE files, and Flutter build folders
   should stay out of version control.
7. **Keep the skeleton honest.** Do not claim a feature works until it is implemented and
   tested. Update this README as phases complete.
8. **Ethics.** Only test hashes created for this project.

### Current limitations (intentional)

- All Java files are placeholders: package declarations and comments only.
- No `main` method exists yet, so the project cannot be executed as an application.
- No TCP, HTTP, heartbeat, hashing, or chunk-distribution code exists.
- The Flutter application has not been generated.
- The Maven build compiles the skeleton, but there is nothing to run.

The next step is Phase 1: agree on the data model and implement the local hashing engine.
