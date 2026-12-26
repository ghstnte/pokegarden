# Play the first visit on your desktop

Use a fresh Creative test world. These commands build a platform high above
a superflat world so the grass far below cannot accidentally pass the test.
The examples below are expected results for you to check in the game.

## Start the game

1. Install Git and JDK 21. In a Bash terminal in a folder for projects, run
   the following commands. On Windows, Git Bash can run the same commands.
   If you already have a clean clone, start at `cd pokegarden`.

   ```sh
   git clone https://github.com/ghstnte/pokegarden.git
   cd pokegarden
   git fetch origin
   git switch feat/phase-4-caterpie-first-playable
   java -version
   ./gradlew test build
   ./gradlew runClient
   ```

   Check that Java reports 21. If necessary set `JAVA_HOME` to your desktop
   JDK folder and run `export PATH="$JAVA_HOME/bin:$PATH"` before Gradle.
   Expect `BUILD SUCCESSFUL` from the build and `PokeGarden loaded` in the
   game terminal. Keep that terminal open. The game log is also in
   `run/logs/latest.log` under the project folder.
2. Choose Singleplayer, Create New World, Creative, commands enabled,
   World Type Superflat. Keep simulation distance at least 5 chunks.
   Complete Cobblemon's starter selection if prompted. Press T to open
   chat and enter each command separately. Scroll up in chat to read long
   reports. Allow a few seconds between changes and checks.

## Build a controlled garden

3. Make the floor and stand in the middle. Stop flying before defining.

   ```text
   /fill -16 100 -16 16 100 16 minecraft:stone
   /tp @s 0.5 101 0.5
   /pokegarden define
   /pokegarden inspect caterpie
   ```

   Expect `Garden defined. Garden in minecraft:overworld centered at 0, 101, 0, radius 16, rank 1.`
   Look for `State ABSENT`, `Meadow tiles: 0 / 6 FAIL (need 6 more)`
   and `Leafy trees: 0 / 1 FAIL (need 1 more)`. A partial scan means the
   simulation is waiting for all garden chunks. Stay near the center.

4. Add five moss blocks and one log. Place leaves **beside** the log.
   Keeping the top empty lets us test the claim later.

   ```text
   /fill 1 100 1 5 100 1 minecraft:moss_block
   /setblock 4 101 3 minecraft:oak_log
   /setblock 5 101 3 minecraft:oak_leaves[persistent=true]
   /pokegarden debug
   ```

   Expect `Meadow tiles: 5 / 6 FAIL (need 1 more)`, one leafy tree,
   zero sheltered branches and no managed visitor.
5. Add the last tile and wait about four seconds.

   ```text
   /setblock 6 100 1 minecraft:moss_block
   /pokegarden inspect caterpie
   ```

   Expect `State APPEARING`, `Edge -16, 101, 0`, an actor ID, and
   `Reachable Leaf Clusters: 0 / 1 FAIL (need 1 more)`. Look west
   toward decreasing X. A Caterpie should wait there. Try
   `/pokegarden rank 0`, wait and check for `ABSENT`. Restore
   `/pokegarden rank 1` and wait for a fresh appearance.
6. Optional path check before feeding. Separate the middle from
   the edge using a square wall **inside** the rim.

   ```text
   /fill -10 101 -10 10 102 -10 minecraft:glass
   /fill -10 101 10 10 102 10 minecraft:glass
   /fill -10 101 -9 -10 102 9 minecraft:glass
   /fill 10 101 -9 10 102 9 minecraft:glass
   /pokegarden inspect caterpie
   ```

   The rim still has room to enter, so the path line can pass. Drop a
   cluster near the center using Q and the items from step 7. It should stay unreachable and
   the actor should remain at the edge. Remove only the glass with
   `/fill -10 101 -10 10 102 10 minecraft:air replace minecraft:glass`.
   The dropped cluster can now become meal one.

## Feed the visitor and give it a home

7. Run `/give @s pokegarden:leaf_cluster 3`. Alternatively, run
   `/give @s minecraft:oak_leaves 6` and put a leaf block in each of two
   separate crafting squares. Take the result three times. Leaf Cluster
   also appears under Ingredients and currently looks like kelp.
8. Stand a few blocks inside the garden, for example at
   `/tp @s -9.5 101 0.5`. Face toward the center, select the cluster
   stack, press **Q once**, and step away so you do not pick it up.
   Let it land on the floor. Avoid dropping on the log or leaves.
   If you already dropped one in step 6, watch that one first.
9. Run `/pokegarden debug`. Expect `State VISITOR` with the same actor
   ID as the latest appearance and a new visit ID. Watch for the step
   inside, walking toward the drop, and the item disappearing. Allow
   several updates for walking. Expect `Meals 1 / 3, claim none`.
   Drop the next item and check for two meals. Run inspect twice.
   Reading progress should leave it at two. Drop the third item.
   Look for `Meals 3 / 3, claim none` and
   `Sheltered Branch claimed: 0 / 1 FAIL (need 1 more)`. The visitor
   should still be a visitor. A stack also works, one item per update.
10. Try a throw now. Run `/give @s cobblemon:poke_ball 8` and right-click
    to throw at the visitor from a few blocks away. A direct hit should
    leave it in the world and out of your party. Check the log below.
11. Give the log a roof. Wait a few seconds, then inspect.

    ```text
    /setblock 4 102 3 minecraft:oak_leaves[persistent=true]
    /pokegarden inspect caterpie
    ```

    Expect `State RESIDENT`, `Meals 3 / 3, claim 4, 101, 3`, and
    `Resident ALL: 2 / 2 PASS (all must pass)`. Look beside the log.
    The visit section may show no loose lure because it has been eaten.
    Write down the actor and visit IDs.

## Check a reload, a missing entity and wild captures

12. Run `/execute as @e[tag=pokegarden:managed] run say Garden actor`.
    Expect one message. Save and Quit to Title. Reopen the same world,
    wait a few seconds, run the same count check and `/pokegarden debug`.
    Expect exactly one message again, the same two IDs, three meals,
    the same claim and no second residency log. Repeat after closing and
    restarting the client for a full restart check.
13. Walk or fly far enough away to unload the platform, then return with
    `/tp @s 0.5 101 0.5`. Repeat the checks. Spawn chunks may stay loaded.
    For a deliberate missing-view test in this disposable world only, run
    `/kill @e[tag=pokegarden:managed,limit=1]`. Wait for removal and a
    full update. The server should restore one actor with the same IDs.
14. Throw another Poké Ball at the resident. Check for the same protection.
    Find an ordinary wild Pokémon elsewhere in the world, outside battle,
    and hit it with a ball. A normal throw can fail. Try again or use
    `/give @s cobblemon:master_ball 1` on a catchable wild Pokémon.
    A successful wild capture should enter your party or boxes and log
    your player name and the species.

Look for these examples in the terminal or log. IDs, player and wild
species will vary. The rank experiment adds an extra withdrawal and
appearance. A miss or an earlier Cobblemon rejection can produce no hit log.

```text
PokeGarden loaded
species:caterpie ABSENT -> APPEARING
species:caterpie APPEARING -> VISITOR
item_consumed by <actor UUID> (meals 1)
item_consumed by <actor UUID> (meals 2)
item_consumed by <actor UUID> (meals 3)
Blocked capture of garden actor <actor UUID>
species:caterpie VISITOR -> RESIDENT
Alex captured Pidgey
```

If progress stops, compare the edge and live coordinates in debug. Stand
back, confirm the drop still exists, and clear a flat two-block-high air
corridor at Y 101. A real navigation failure can occur even when the simple
walking map passes. Keep the report and the nearby log lines for review.
