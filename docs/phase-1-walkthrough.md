# Phase 1 — Follow a capture into the log

PokeGarden now has two jobs. When Fabric starts the mod, it registers a
listener and prints a startup message. Later, each time Cobblemon reports a
successful catch, that listener logs who caught which species. It leaves
the catch alone. The garden and its rules come in later phases.

## Build it

Open a terminal in the folder containing `gradlew`. A JDK (Java Development
Kit) includes the tools that compile and run Java. On this server we installed
Eclipse Temurin 21.0.13.1+2 for Linux x64 after checking the archive against
Adoptium's SHA-256 checksum. A checksum lets you check that the downloaded
bytes match the publisher's copy.

```sh
export JAVA_HOME="$HOME/jdks/jdk-21"
export PATH="$JAVA_HOME/bin:$PATH"
java -version
./gradlew build
```

The first two commands select that JDK for this terminal. On another machine
use the location of your own JDK 21. The first build needs an internet
connection and takes longer because it downloads Minecraft and the mods.
Look for `BUILD SUCCESSFUL` and `pokegarden-0.1.0.jar`
in `build/libs/`. A JAR is an archive of compiled Java classes and resources.

## How the files work together

**Gradle** is the program that runs tasks such as compiling Java, running
tests and packaging the result. Start at the top level of the project.

1. `gradlew` (Linux and macOS) and `gradlew.bat` (Windows) launch the
   **Gradle wrapper**. The small program in `gradle/wrapper/gradle-wrapper.jar`
   reads `gradle/wrapper/gradle-wrapper.properties`. That file gives it the
   download address and checksum for Gradle 9.9.4. Everyone gets the same
   build tool without installing Gradle separately. [.gitattributes](../.gitattributes)
   tells Git to keep the line endings each script expects on its system.
2. [settings.gradle](../settings.gradle) names the project `pokegarden`.
   The `pluginManagement` block tells Gradle where to find plugins, which
   add capabilities to a build. Fabric publishes its plugin on Fabric Maven.
3. [gradle.properties](../gradle.properties) gives Gradle up to 3 GB of Java
   heap space for large tasks and names the versions used below. For example,
   Gradle substitutes `1.21.1` wherever the build asks for `${minecraft_version}`.
4. [build.gradle](../build.gradle) is the recipe. `plugins` enables **Fabric
   Loom**, which prepares Minecraft for development. `group` identifies the
   developer and `version` labels this release of PokeGarden. Gradle combines
   the project name and version to name the output JAR.
5. `repositories` adds the Cobblemon download site for the `com.cobblemon`
   group. Loom already supplies the Minecraft, Fabric and Maven Central
   repositories. Under `dependencies`, read each quoted address as
   `group:artifact:version`. For example, `com.cobblemon:fabric:1.8.4+1.21.1`
   asks for Cobblemon's Fabric edition built for our Minecraft version.
   `modImplementation` makes a mod available to the Java compiler and to
   the development game. Players install the required mods separately.
6. The `java` block selects Java 21 as the compiler toolchain.
   `processResources` copies files from `src/main/resources` into the build.
   Declaring the version as an input tells Gradle to redo this step when it
   changes. `expand` replaces `${version}` in the copied metadata with `0.1.0`.
   You can see the result in `build/resources/main/fabric.mod.json`.

### Why Loom changes names

Many names inside the released Minecraft 1.21.1 game are short and hard to
read. **Mappings** are a table connecting different names for the same
classes, fields and methods. `loom.officialMojangMappings()` selects Mojang's
readable names. For example, Java code can refer to `ServerPlayer`.

**Remapping** means using that table to rewrite references in compiled code.
Loom prepares readable versions of Minecraft and the other mods for the
compiler. When you build, its `remapJar` task translates references in
PokeGarden to the intermediary names Fabric uses to load mods for this game
version. This is why we inspect the JARs on the compiler's search path
(the *classpath*) as well as the original download.

### Why a Java project applies the Kotlin plugin

PokeGarden is entirely Java. Cobblemon uses Kotlin, which stores extra
descriptions of properties and their types in a class annotation called
`@kotlin.Metadata`. At startup, Cobblemon uses reflection to read those
descriptions on `Species`. Fabric's **Intermediary** name for one of the
types is `net.minecraft.class_2960`. In our development game the same class
has Mojang's name, `net.minecraft.resources.ResourceLocation`.

Loom 1.17.21 rewrites the compiled instructions but only remaps Kotlin
metadata when `org.jetbrains.kotlin.jvm` is applied in [build.gradle](../build.gradle).
We use 2.2.20 to match Cobblemon's Kotlin. Without it, reflection looks for
`class_2960` and startup fails. If you built before this change, delete
`.gradle/loom-cache/remapped_mods` once so Loom rebuilds the development JARs.

We checked the `d2` list in `javap -v` on the remapped Cobblemon 1.8.4+1.21.1
JAR. Three references in `SpeciesAdditions` and four in `Species` changed
to `ResourceLocation`. Loading `SpeciesAdditions$AdditionParameterAdapter`
with Java's `Class.forName` then ran the same reflection code successfully.

## Follow the code in the order it runs

### 1. Fabric finds PokeGarden

A **mod loader** finds installed mods, checks what they need and runs their
startup code. Fabric Loader reads [fabric.mod.json](../src/main/resources/fabric.mod.json)
at the root of our JAR. `schemaVersion` tells it how to read the file.
`id` is the machine-readable name, `name` is what people see and `version`
identifies the release. `environment: "*"` allows both a client and a dedicated
server to load the mod.

`depends` lists the requirements Fabric checks at launch. We require Loader
0.17.2 or later, Fabric API 0.116.6 or later, Java 21 or later and Cobblemon
1.8.4. The `~1.21.1` range starts at Minecraft 1.21.1 and ends before 1.22.
Cobblemon itself requires 1.21.1. Fabric API is a separate mod providing
shared tools to mods such as Cobblemon.

An **entrypoint** is where Fabric hands control to our code. Follow the name
under `entrypoints.main` to
[PokeGardenMod.java](../src/main/java/dev/ghstnte/pokegarden/PokeGardenMod.java).

### 2. Java registers the listener

- `package` names the group of related classes. The dots match the folders
  under `src/main/java`. Each `import` lets us use a short name like `Logger`
  instead of spelling out its package each time.
- `public` lets Fabric access the class. `final` on a class means another
  class cannot extend it. `implements ModInitializer` is a promise to provide
  Fabric's startup method, `onInitialize()`.
- `LoggerFactory.getLogger("pokegarden")` asks the SLF4J logging library for
  a named logger. `private` keeps the field inside this class, `static` gives
  the class one shared copy and `final` keeps that reference fixed.
- `@Override` asks the compiler to check the method against the promise.
  `void` means the method returns no value. The empty parentheses mean
  Fabric passes no arguments.
- The first line inside the method passes our logger to the adapter. After
  registration returns, `LOGGER.info` writes `PokeGarden loaded`. We can see
  this message before anyone catches a Pokémon.

### 3. Cobblemon reports a catch

Open [CobblemonAdapter.java](../src/main/java/dev/ghstnte/pokegarden/integration/CobblemonAdapter.java).
Keeping all Cobblemon calls here gives us one place to check when its API
changes. The private constructor stops other classes from creating an adapter
object. The registration method is `static`, so we call it on the class itself.

An **event** is a message about something that happened. An **observable**
is an object that sends those messages to registered listeners. In
`CobblemonEvents.POKEMON_CAPTURED.subscribe(event -> { ... })`, the call to
`subscribe` happens once at startup. The part starting with `event ->` is a
Java lambda, a small function saved for later. Cobblemon calls it once per
delivered capture event.

1. `event.getPlayer()` gives us the server player. `getScoreboardName()`
   returns that player's profile name as a Java `String` (text).
2. `event.getPokemon()` gives us the caught individual. `getSpecies()` looks
   up its species and `getName()` reads the species name, even if the
   individual has a nickname.
3. `logger.info("{} captured {}", player, species)` fills the two placeholders
   from left to right. For example, a log line could read `Alex captured Caterpie`.

A **mixin** changes another class's code as it loads. Cobblemon already sends
the message we need, so subscribing is enough. The compiled event offers no
cancellation method. A future rule preventing catches of garden residents
will need a separate check earlier in the capture process.

## Check the dependencies and signatures yourself

We checked [Fabric's game and Loader versions](https://meta.fabricmc.net/v2/versions),
[Fabric API releases](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml)
and [Loom releases](https://maven.fabricmc.net/net/fabricmc/fabric-loom/maven-metadata.xml).
We used Minecraft 1.21.1, Loader 0.20.1, Fabric API 0.116.6+1.21.1 and
the remapping plugin from Loom 1.17.21. That Loom release runs on Java 21.
The newer 1.18, 1.19 and 1.20 releases we checked require Java 25.

[Cobblemon's Java example](https://gitlab.com/cable-mc/cobblemon-mdks/-/tree/master/fabric-java)
is a useful starting point. For 1.8.4F we checked the
[actual dependency list](https://artefacts.cobblemon.com/releases/com/cobblemon/fabric/1.8.4+1.21.1/fabric-1.8.4+1.21.1.pom)
and both JARs below. Run these Bash commands from the project after building.
`find` locates files and `jar tf` lists an archive's contents.

```sh
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
find "$cache" -type f -name '*1.8.4*1.21.1*.jar'
raw=$(find "$cache/modules-2" -name 'fabric-1.8.4+1.21.1.jar' -print -quit)
jar tf "$raw" | grep -E 'META-INF/jars/|CobblemonEvents.class|PokemonCapturedEvent.class'
./gradlew dependencies --configuration runtimeClasspath
```

The downloaded JAR identifies itself as `cobblemon` version `1.8.4+1.21.1`.
Its event classes are directly inside it. Under `META-INF/jars/` it bundles
Fabric Language Kotlin 1.13.6+kotlin.2.2.20. Gradle also resolves that
library, Kotlin standard library 2.2.20, GraalVM JavaScript 22.3.0 and MongoDB
drivers 4.10.2 through Cobblemon for development. These are *transitive*
dependencies, meaning our dependency asks for them. We confirmed they were on
the runtime classpath. PokeGarden itself only needs Java source files.

Loom puts the remapped copies in the project's hidden `.gradle` folder.
The middle of each file name can change, so the commands use `*` to match it.
`javap` reads the compiled classes. `-classpath` points it at the archive,
`-v` shows annotations and `-c` shows the instructions in a method.

```sh
cob=$(find .gradle/loom-cache -path '*/com/cobblemon/*' -name '*1.8.4+1.21.1.jar' -print -quit)
mc=$(find .gradle/loom-cache -name 'minecraft-merged-*-1.21.1-*.jar' ! -name '*-sources.jar' -print -quit)
loader=$(find "$cache/modules-2" -name 'fabric-loader-0.20.1.jar' -print -quit)
base=com.cobblemon.mod.common
jar tf "$cob" | grep -E 'CobblemonEvents.class|PokemonCapturedEvent.class'
javap -classpath "$loader" net.fabricmc.api.ModInitializer
javap -classpath "$cob" -v "$base.api.events.CobblemonEvents" | grep -A8 'public .* POKEMON_CAPTURED;'
javap -classpath "$cob" "$base.api.reactive.EventObservable" "$base.api.reactive.SimpleObservable" "$base.api.reactive.Observable" | grep -E 'class |interface | subscribe\(java'
javap java.util.function.Consumer
javap -classpath "$cob" "$base.api.events.pokemon.PokemonCapturedEvent"
javap -classpath "$cob" "$base.pokemon.Pokemon" "$base.pokemon.Species" | grep -E 'class | getSpecies\(| getName\('
javap -classpath "$mc" net.minecraft.server.level.ServerPlayer | head
javap -classpath "$mc" -c net.minecraft.world.entity.player.Player | grep -A6 'String getScoreboardName'
```

Here are the signatures used by the mod. A signature tells you the name,
the inputs in order and the type of result. The long names include the
packages so you can compare them with the output.

```text
ModInitializer
  public abstract void onInitialize();

CobblemonEvents
  public static final com.cobblemon.mod.common.api.reactive.EventObservable<com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent> POKEMON_CAPTURED;

Observable<T>
  public default com.cobblemon.mod.common.api.reactive.ObservableSubscription<T> subscribe(java.util.function.Consumer<T>);

SimpleObservable<T>
  public com.cobblemon.mod.common.api.reactive.ObservableSubscription<T> subscribe(java.util.function.Consumer<T>);

java.util.function.Consumer<T>
  public abstract void accept(T);

PokemonCapturedEvent
  public final com.cobblemon.mod.common.pokemon.Pokemon getPokemon();
  public final net.minecraft.server.level.ServerPlayer getPlayer();

Pokemon
  public final com.cobblemon.mod.common.pokemon.Species getSpecies();

Species
  public final java.lang.String getName();

net.minecraft.world.entity.player.Player
  public java.lang.String getScoreboardName();
```

- The field has `ACC_PUBLIC, ACC_STATIC, ACC_FINAL` and `kotlin.jvm.JvmField`
  (Kotlin's `@JvmField`). Java can read it directly on `CobblemonEvents`.
- `EventObservable<T>` extends `SimpleObservable<T>`, which implements
  `Observable<T>`. This explains where `subscribe` comes from. Here `T`
  stands for `PokemonCapturedEvent`. The Java `Consumer` accepts one event
  and returns nothing. We can ignore the returned subscription because the
  listener should stay active for the whole run.
- The original download calls the player type `net.minecraft.class_3222`.
  The remapped JAR calls it `ServerPlayer`. That class extends `Player` and
  inherits `getScoreboardName()`. Its instructions read the game profile's name.

## Test and run

Run `./gradlew test` for just the tests. In the build file, `junit-bom` keeps
the JUnit 5.14.5 libraries compatible. Jupiter provides `@Test` and assertions
(checks of expected values). The launcher and `useJUnitPlatform()` let Gradle
find and run those methods. Tests stay out of the mod JAR.

In [PokeGardenModTest.java](../src/test/java/dev/ghstnte/pokegarden/PokeGardenModTest.java),
the first test opens the processed metadata as a stream of bytes.
The `try` block closes the stream automatically. The reader decodes UTF-8
text and Gson turns the JSON into an object. The assertions check that the
file exists and that its ID and entrypoint match our code. The second test
calls the real startup method. It fails if registration throws an exception,
for example because a runtime library is missing. [The ignore list](../.gitignore)
keeps the resulting local `logs/` folder out of Git.

For a separate headless check during development, we used a temporary Mockito
test outside the project. It initialized Minecraft's registries and sent a mock
event through the real observable. The log contained `TestPlayer captured
TestSpecies` once. The additional signatures checked with `javap` were
`public static void tryDetectVersion()` on `net.minecraft.SharedConstants`,
`public static void bootStrap()` on `net.minecraft.server.Bootstrap` and
`public final void post(T...)` on `EventObservable<T>`.

To see a real capture on a computer with a display, run `./gradlew runClient`.
Open a single-player world, catch a wild Pokémon and look in the terminal or
`run/logs/latest.log` for the startup message and one line with the player
and species. A failed throw should produce no capture line. On a headless
machine, `./gradlew tasks` lists `runClient` without starting the game.
