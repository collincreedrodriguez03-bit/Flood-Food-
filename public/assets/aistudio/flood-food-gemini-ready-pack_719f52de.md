# Flood Food — Gemini Ready Pack
Date: 2026-12-21. State: specified/prototype claimed by Claude PDF, not hand-verified by Collin/Creed.

## Review verdict
PDF is mostly aligned, not 100%. Do not give Gemini the PDF alone. Give PDF + correction blocks below.

### Must-fix conflicts
1. Victory in PDF prototype: no Flood-held location remains. Locked win is stricter: all Flood bodies + all Flood-held locations/nests destroyed.
2. Defeat in PDF prototype: no Marines/civilians remain. Proposed lose rule is broader: no HQ/location + no rebuild group, or no civilians/military/production. Prototype defeat can trigger too early.
3. Wave start Mass 25 / threshold 25 can launch a wave before consumption or successful attacks. Locked timing/escalation is from consumption + successful attacks only; no wave-number term, no fixed/max-wait timer.
4. Unattended simulation every 10 seconds and spread after 3 idle ticks is timer-driven. It must be driven by consumption/infestation/attack events, or labeled PLACEHOLDER and removed.
5. Later landings spawning 4 Marines + 6 civilians is PLACEHOLDER, not locked cargo/convoy design.
6. Locked unit counts are missing from prototype: Space 6, Air 4, Ground 4, Infantry 5. Prototype has Marine/civilian/transport/escort only.
7. Infestation elaborations, Credit source/use, buildings, map numbers, multipliers, escort orbit behavior, Pure Form Mass 80, Juggernaut merge 5, Carrier blast are PROPOSED/PLACEHOLDER unless Collin approves.
8. Implemented claims are headless-tested only. Rendering, touch/mouse, phone layout, performance, game feel are unverified.

## Copy for Gemini AI Studio — Block 1: authority and corrections
```text
You are building Flood Food v1 in Google Gemini AI Studio as a single-player HTML web game. I will provide a PDF specification. Treat labels strictly: LOCKED cannot change; PROPOSED is not approved; PLACEHOLDER is temporary; OPEN is undecided. Never invent details as locked. Accuracy, precision, correctness, direction first; $0 budget; private fan prototype; original pixel art only, no ripped Halo/Rusted Warfare/Mindustry assets, logos, sounds, or sprites.

Before coding, audit the PDF and list conflicts. Apply these corrections over the PDF prototype:
- Win only when all Flood bodies AND all Flood-held locations/nests are destroyed.
- Do not use defeat = no Marines/civilians only. Use proposed lose rule only as PROPOSED: no HQ/location + no transport/civilian rebuild group, or no civilians/military/production with no rebuild path.
- Waves launch only from Flood Mass gained by consuming civilians/passive entities/buildings/vehicles and successful attacks on player. No wave-number term. No fixed/max-wait timer. No starting Mass that instantly launches a wave before consumption/attacks.
- Unattended locations simulate by events: consumption, infestation, attacks, production, alerts. Do not spread Flood by idle timer ticks.
- Later landings must not spawn free Marines/civilians unless labeled PLACEHOLDER.
Label every feature implemented, planned, placeholder, or unknown. Do not claim working without test steps/evidence.
```

## Copy Block 2: locked core
```text
LOCKED core: 2D pixel flat top-down RTS survival, camera flat top-down only, never 2.5D/isometric/third-person. Graphics view Rusted Warfare; individual control feel Spartan Assault; squad/base feel Halo Wars; factory/power/supply/wave mechanics Mindustry. Waves + survival. Single-player. V1 HTML, Roblox deferred.
Factions: player UNSC Humans; enemy Flood one entity many bodies; passive civilians/entities/buildings/vehicles are Flood food; later Forerunner, Covenant, Banished, Ancient Human not in v1.
Map: 12 locations = Frozen/Desert/Jungle planets x3 + Ring x3. Flood starts randomly in 1 Ring location, leaving 11 landing choices. Start in space with escort + transport, random cargo troops/buildings/civilians/power/supply. Every location can support max base + a little beyond, with supply/power/civilian tradeoffs. Space and location maps relatively big and wrapped edge-to-opposite.
Transport transition 2 seconds fade/load. Civilians/passive entities are one worker type with visual/job variants, work to get supply/power and make buildings function. Passive buildings/vehicles untouched at start can be claimed/protected or infested into Flood units/structures. Flood behavior canon Halo-like where it does not conflict with locked infestation design.
```

## Copy Block 3: canonical unit look rule
```text
Unit look is critical. Make original top-down pixel sprites, pointing up, readable silhouette first, canonically accurate shape/color/role. No generic tanks/ships/soldiers. Each unit must be identifiable by silhouette at game zoom without its name label. Use olive/gray/white UNSC military colors, tan/blue passive civilian colors, flesh/brown/toxic-green Flood biomass. Add selection ring, health bar, team marker, muzzle/tracer, hit flash, infestation growth overlay. Vehicles/ships rotate smoothly; infantry squads show multiple small figures in formation. Do not use ripped sprites or logos.
Sprite starting sizes: infantry squad 32x32, civilian 16x16, ground vehicle 48x32, air 56x40, small space ship 96x48, capital ship 160x80, building 64x64 or larger. Keep pixel edges crisp, image smoothing off.
```

## Copy Block 4: UNSC roster look
```text
LOCKED counts: Space 6, Air 4, Ground 4, Infantry 5. CREED-DECIDED roster, canon look:
Space: Phoenix-class support ship = long colony/support carrier with side pods; Paris-class heavy frigate = long narrow frigate, forked bow, engine block rear; Halberd-class destroyer = sleek angular destroyer, pointed bow; Marathon-class heavy cruiser = bulky armored cruiser, layered hull; Epoch-class heavy carrier = very wide flat carrier deck, hangar sides; Sahara-class Prowler = black stealth angular wedge, low profile, minimal lights.
Air: D77 Pelican = twin side nacelles, rear troop ramp, chin cockpit; AV-14 Hornet = small VTOL, twin side rotors, open cockpit; UH-144 Falcon = tandem-rotor helicopter, side gunner doors; AC-220 Vulture = huge heavy gunship, four engine pods, missile racks.
Ground: M12 Warthog = open 4-wheel jeep, rear turret; M808 Scorpion = four separate track pods, long cannon, low hull; M9 Wolverine = armored hull with twin missile pods; SP42 Cobra = long railgun vehicle, deployed stabilizers when firing.
Infantry: Marine squad = green armor, helmet, assault rifles; Hellbringer squad = bulky flame gear, fuel tanks, flamethrowers; ODST squad = black drop armor, full visor, suppressed weapons; Spartan-II = large MJOLNIR armor, green plates, gold visor; Cyclops = powered exosuit frame, exposed pilot, heavy arms.
```

## Copy Block 5: passive + Flood look
```text
Passive: civilian worker variants with work clothes/tools, medic white/red cross, engineer orange vest, militia light armor, scientist white coat; supply truck, colony hauler, ambulance, engineering vehicle, medevac Pelican, civilian VTOL, Albatross dropship, cargo lifter; colony transport, civilian freighter, mining hauler, medical ship, fuel tanker, survey ship. Passive buildings: homes, farms, warehouses, depots, clinics, hangars, docks, power plants. They look civilian/industrial, not military.
Flood: Infection Form = small round spore body, tentacles, glowing center; Combat Form = twisted humanoid host, elongated arm/claws, biomass chest; Carrier Form = swollen bloated torso sac, small legs, bursting spores; Pure Stalker = quadruped spiky form; Pure Tank = huge hulking biomass brute; Pure Ranged = rooted/anchored form with spine projectiles; Juggernaut = massive merged command form; Biomass Nest/Hive = pulsing flesh mound, tendrils, spore vents. Infested vehicles/buildings keep original silhouette under biomass growth so player recognizes what was lost.
```

## Copy Block 6: first Gemini build order
```text
First deliverable: audit + corrected plan only, no code. List LOCKED, PROPOSED, PLACEHOLDER, OPEN, conflicts fixed, and exact Slice 1 scope.
Slice 1 after audit approval: one wrapped location map, flat top-down camera pan/zoom, menu/HUD, selectable Marine squad + civilians, passive buildings/vehicles, one Flood nest, Infection/Combat/Carrier forms, infestation meter, claim/infest/destroy, win/lose checks using corrected rules, unit sprite sheet preview page showing every roster unit silhouette at game size.
Acceptance test: screenshot/video proof for camera wrap, selection/orders, claiming, infestation conversion, wave only after consumption/attack, victory only after bodies+nests gone, defeat not triggering while rebuild path remains, phone + desktop layout.
```
