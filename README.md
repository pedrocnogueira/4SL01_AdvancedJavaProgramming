# Robotic Factory Simulator

A robotic factory simulator built for the **Advanced Java Programming** course
(Télécom Paris / Institut Polytechnique de Paris, SLR201 / 4SL01). Robots navigate
a factory of rooms, machines and conveyors, visiting their target components.

The project evolves one simulator through four exercises, each building on the last:

| Exercise | Theme | What it adds |
|---|---|---|
| 1 | Concurrent programming | Each component runs on its own thread; synchronized movement, livelock-free navigation |
| 2 | Logging & client-server persistence | `java.util.logging` config; a socket **persistence server** to save/open models remotely |
| 3 | Microservices & REST | A Spring Boot **simulation microservice**; the model is made JSON-serializable (Jackson); a viewer that drives a simulation it doesn't host, over REST |
| 4 | Event-driven microservices | The microservice publishes each model change to a **Kafka** topic; the viewer consumes events instead of polling |

## Repository layout

```
fr.tp.inf112.projects.robotsim/                 Core simulator (plain-Java, Eclipse project)
  src/.../model        factory model (Factory, Robot, Room, ...), Jackson-serializable
  src/.../app          SimulatorApplication (monolith), RemoteSimulatorApplication (distributed viewer)
  src/.../net          FactoryPersistenceServer (socket server)
  libs/                vendored dependencies (canvas, graph, jgrapht, Jackson, kafka-clients)
fr.tp.slr201.projects.robotsim.service.simulation/   Spring Boot simulation microservice (Maven)
helloworld-service/                              Minimal Spring Boot warm-up (Exercise 3)
```

## Branches

- **`main`**: the full project through Exercise 4 (event-driven / Kafka).
- **`exercise-3`**: a snapshot at the end of Exercise 3 (the REST/polling distributed
  viewer, before the Kafka refactor).

## Prerequisites

- **JDK 17** or newer (everything targets Java 17)
- **Maven** (for the microservice)
- **Apache Kafka** on `localhost:9092` (Exercise 4 only), e.g. `brew install kafka`

## Build

- **Eclipse:** `File → Import → Existing Projects into Workspace` and select
  `fr.tp.inf112.projects.robotsim` (its `.classpath` references the vendored `libs/`).
  Import the microservice with `File → Import → Existing Maven Projects`.
- **Command line:** the simulator compiles against `libs/`; the microservice builds with
  `mvn compile` (it uses the simulator via a vendored `lib/robotsim.jar`, so no `mvn install`
  of the simulator is needed).
- **After changing the simulator**, rebuild the microservice's vendored jar for Java 17 (from
  `fr.tp.inf112.projects.robotsim`):

  ```
  javac --release 17 -d /tmp/robotsim-classes \
        -cp "$(find libs -name '*.jar' ! -path '*/jgrapht/*' | tr '\n' ':')libs/jgrapht/lib/jgrapht-core-1.5.2.jar:libs/jgrapht/lib/jheaps-0.14.jar" \
        $(find src -name '*.java')
  jar cf ../fr.tp.slr201.projects.robotsim.service.simulation/lib/robotsim.jar -C /tmp/robotsim-classes fr
  ```

## Run

Shared Eclipse launch configurations for everything below are in
`fr.tp.inf112.projects.robotsim/config/` (`Run → Run Configurations...`). They run from the
project folder with `config/logging.properties`.

A sample model, **`test.factory`** (the factory built by `SimulatorApplication`), is in
`fr.tp.inf112.projects.robotsim/`. The persistence server serves and saves the `.factory` files
of its working directory, which is that folder when started from its launch configuration.

### Monolithic simulator (Exercises 1-2)
Start `FactoryPersistenceServer` (port **2800**), then run `SimulatorApplication` and
**Animation → Start**. `File → Save/Open Canvas` persists models through the persistence server.

### Distributed simulator (Exercises 3-4)
1. (Ex4 only) Start Kafka: `brew services start kafka`
2. Start `FactoryPersistenceServer` (port **2800**).
3. Start the microservice: `mvn spring-boot:run` in
   `fr.tp.slr201.projects.robotsim.service.simulation` (port **8080**).
4. Run `RemoteSimulatorApplication`, then `File → Open` `test.factory` (or a model you saved)
   and **Animation → Start**.

The microservice reads the model from the persistence server and runs the simulation; the
viewer displays the live model, by **polling REST** on `exercise-3`, or by **consuming Kafka
events** (topic `simulation-<model id>`) on `main`.

The REST API (`SimulationController`) is available either way:

| Method | Path | Action |
|---|---|---|
| `POST` | `/simulation/{id}` | start simulating model `{id}`, read from the persistence server (`true`/`false`); a model already running keeps its simulation |
| `GET` | `/simulation/{id}` | current state of the model as JSON, or `404` if it is not being simulated |
| `DELETE` | `/simulation/{id}` | stop the simulation |

## Tests

`TestRobotSimSerializationJSON` (JUnit 5, in the simulator's `test/` source folder) checks that
the JSON round-trip keeps the whole model and that the round-tripped model still simulates. Run
it with the `config/TestRobotSimSerializationJSON.launch` JUnit launch configuration.

## Beyond the project requirements

A few things here go beyond what the exercise handouts strictly asked for, added for better
organization, robustness or real-world fidelity:

- **Deterministic start/stop.** Stopping a simulation ends every component thread (waiting robots
  are woken so they can exit), and starting one waits for a previous run's threads to finish, so
  repeated start/stop cycles never leak or double threads.
- **Service robustness.** A `POST` for an already-running model keeps it running instead of
  orphaning its threads; `GET` for a model that is not simulated returns `404`; the Kafka topic
  is created explicitly (so brokers with topic auto-creation disabled still work); and model ids
  are sanitized for topic names and percent-encoded in the service URI.
- **Single source of truth for shared configuration.** `RobotSimObjectMapper` (the Jackson
  mapper) and `SimulationTopicsUtils` (the broker address and per-factory topic name) are shared
  by the producer, the consumer and the test, so both sides always agree.
- **Self-contained microservice build.** The simulator is vendored into the service as
  `lib/robotsim.jar` (its libraries referenced by relative path), so the service builds with no
  `mvn install` step for the simulator.
- **JUnit 5 serialization test** in its own `test/` source folder, kept off the simulator's main
  classpath and out of the vendored jar, with a shared launch configuration.
- **Developer convenience.** Shared Eclipse launch configurations for every runnable, and a
  committed sample `test.factory`, so the whole stack runs out of the box.

## Notes

- A model `id` is its persistence file name **including the `.factory` extension**
  (e.g. `POST /simulation/mymodel.factory`). Characters that Kafka does not allow in topic
  names (e.g. spaces) are replaced with `_` in the topic name.
- **Stop the animation before `File → Save`**: the save prompt is modal and the running
  simulation otherwise keeps the UI thread busy.
