# Robotic Factory Simulator

A robotic factory simulator built for the **Advanced Java Programming** course
(Télécom Paris / Institut Polytechnique de Paris, SLR201 / 4SL01). Robots navigate
a factory of rooms, machines and conveyors, visiting their target components.

The project evolves one simulator through four exercises, each building on the last:

| Exercise | Theme | What it adds |
|---|---|---|
| 1 | Concurrent programming | Each component runs on its own thread; synchronized movement, livelock-free navigation |
| 2 | Logging & client–server persistence | `java.util.logging` config; a socket **persistence server** to save/open models remotely |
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

- **`main`** — the full project through Exercise 4 (event-driven / Kafka).
- **`exercise-3`** — a snapshot at the end of Exercise 3 (the REST/polling distributed
  viewer, before the Kafka refactor).

## Prerequisites

- **JDK 17+**
- **Maven** (for the microservice)
- **Apache Kafka** on `localhost:9092` (Exercise 4 only) — e.g. `brew install kafka`

## Build

- **Eclipse:** `File → Import → Existing Projects into Workspace` and select
  `fr.tp.inf112.projects.robotsim` (its `.classpath` references the vendored `libs/`).
  Import the microservice with `File → Import → Existing Maven Projects`.
- **Command line:** the simulator compiles against `libs/`; the microservice builds with
  `mvn compile` (it uses the simulator via a vendored `lib/robotsim.jar`, so no `mvn install`
  of the simulator is needed).

## Run

### Monolithic simulator (Exercises 1–2)
Run `SimulatorApplication`, then **Animation → Start**. `File → Save/Open Canvas` persists
models to the running `FactoryPersistenceServer` (port **2800**).

### Distributed simulator (Exercises 3–4)
1. (Ex4 only) Start Kafka: `brew services start kafka`
2. Start `FactoryPersistenceServer` from a directory containing your `.factory` model files
   (port **2800**).
3. Start the microservice: `mvn spring-boot:run` in
   `fr.tp.slr201.projects.robotsim.service.simulation` (port **8080**).
4. Run `RemoteSimulatorApplication`, then `File → Open` a model and **Animation → Start**.

The microservice reads the model from the persistence server and runs the simulation; the
viewer displays the live model — by **polling REST** on `exercise-3`, or by **consuming Kafka
events** (topic `simulation-<model id>`) on `main`.

The REST API (`SimulationController`) is available either way:

| Method | Path | Action |
|---|---|---|
| `POST` | `/simulation/{id}` | start simulating model `{id}`, read from the persistence server |
| `GET` | `/simulation/{id}` | current state of the model as JSON |
| `DELETE` | `/simulation/{id}` | stop the simulation |

## Notes

- A model `id` is its persistence file name **including the `.factory` extension**
  (e.g. `POST /simulation/mymodel.factory`).
- **Stop the animation before `File → Save`** — the save prompt is modal and the running
  simulation otherwise keeps the UI thread busy.
