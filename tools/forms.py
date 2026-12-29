#!/usr/bin/env python3
"""Copies the 3D form demos JIM uses out of talktofit-3d-exercises (MIT) into app/src/main/assets/form.

    git clone --filter=blob:none https://github.com/cihataykas/talktofit-3d-exercises ttf
    python3 tools/forms.py ttf

JIM id -> library id. An exercise that has no good match is left out, and JIM then shows no "See form" button for it.
"""
import json, os, re, shutil, struct, subprocess, sys

MAP = dict(l.split() for l in """
bench_press barbell-bench-press
incline_bench_press barbell-incline-bench-press
decline_bench_press decline-barbell-bench-press
db_bench_press dumbbell-bench-press
incline_db_press dumbbell-incline-bench-press
db_fly dumbbell-chest-fly
incline_db_fly dumbbell-incline-chest-fly
smith_bench_press smith-machine-bench-press
smith_incline_press smith-machine-incline-bench-press
machine_chest_press machine-chest-press
pec_deck machine-pec-fly
cable_crossover cable-high-to-low-fly
low_cable_fly cable-low-to-high-fly
push_up push-up
chest_dip parallel-bar-dips
deadlift barbell-deadlift
barbell_row barbell-bent-over-row
pull_up pull-ups
chin_up chin-ups
lat_pulldown lat-pulldown
close_grip_pulldown narrow-pulldown
seated_cable_row machine-seated-cable-row
db_row dumbbell-single-arm-row
tbar_row machine-plate-loaded-t-bar-row
machine_row machine-neutral-row
straight_arm_pulldown straight-arm-lat-pulldown
hyperextension machine-45-degree-back-extension
rack_pull barbell-rack-pull
ohp barbell-overhead-press
db_shoulder_press dumbbell-seated-overhead-press
smith_shoulder_press smith-machine-seated-overhead-press
machine_shoulder_press selectorized-overhead-press-machine
arnold_press arnold-press
lateral_raise dumbbell-lateral-raise
cable_lateral_raise cable-low-single-arm-lateral-raise
machine_lateral_raise machine-lateral-raise
front_raise dumbbell-front-raise
rear_delt_fly dumbbell-rear-delt-fly
reverse_pec_deck reverse-pec-deck
face_pull cable-rope-face-pulls
upright_row barbell-upright-row
barbell_shrug barbell-shrug
db_shrug dumbbell-shrug
barbell_curl barbell-curl
ez_curl ez-bar-curl
db_curl dumbbell-curl
hammer_curl dumbbell-hammer-curl
incline_db_curl dumbbell-incline-curl
preacher_curl ez-bar-preacher-curl
machine_preacher_curl machine-preacher-curl
cable_curl cable-bar-curl
concentration_curl dumbbell-concentration-curl
tricep_pushdown cable-bar-pushdown
rope_pushdown cable-rope-pushdown
overhead_cable_extension cable-rope-overhead-tricep-extension
skull_crusher ez-bar-skullcrusher
close_grip_bench barbell-close-grip-bench-press
db_overhead_extension dumbbell-seated-overhead-tricep-extension
bench_dip bench-dips
machine_dip machine-dips
db_kickback dumbbell-tricep-kickback
wrist_curl dumbbell-wrist-curl
reverse_curl reverse-grip-barbell-curl
squat barbell-squat
front_squat front-squat
smith_squat smith-machine-squat
hack_squat machine-hack-squat
leg_press machine-leg-press
leg_extension machine-leg-extension
goblet_squat dumbbell-goblet-squat
bulgarian_split_squat dumbbell-bulgarian-split-squat
walking_lunge dumbbell-walking-lunges
step_up dumbbell-step-up-high
rdl barbell-romanian-deadlift
db_rdl dumbbell-stiff-leg-deadlift
lying_leg_curl lying-leg-curl
seated_leg_curl seated-leg-curl
good_morning good-mornings
hip_thrust barbell-hip-thrust
hip_abduction machine-hip-abduction
cable_kickback cable-kickback
sumo_deadlift sumo-deadlift
standing_calf_raise standing-calf-raise-machine
seated_calf_raise machine-seated-calf-raise
leg_press_calf_raise calf-press
plank front-plank-on-elbows
side_plank elbow-side-plank
crunch crunches
cable_crunch kneeling-cable-crunch
hanging_leg_raise hanging-leg-raise
lying_leg_raise lying-straight-leg-raise
russian_twist bodyweight-russian-twist
kettlebell_swing kettlebell-swing
burpee burpee
treadmill treadmill-run
stationary_bike upright-stationary-bike
elliptical elliptical
stair_climber stair-climber
rowing_machine steady-state-rowing-machine
skipping jump-rope
""".split("\n") if l.strip())


def need(src, paths):
    """Fetches only these files from the partial clone."""
    missing = [p for p in paths if not os.path.exists(os.path.join(src, p))]
    if missing:
        with open(os.path.join(src, ".git/info/sparse-checkout"), "a") as f:
            f.write("".join(f"/{p}\n" for p in missing))
        subprocess.run(["git", "-C", src, "sparse-checkout", "reapply"], check=True)
    for p in paths:
        assert os.path.exists(os.path.join(src, p)), p


def header(path):
    b = open(path, "rb").read()
    assert b[:4] == b"TTF1", path
    n = struct.unpack("<I", b[4:8])[0]
    return json.loads(b[8:n].decode())


def main(src):
    here = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out = os.path.join(here, "app/src/main/assets/form")
    lib = open(os.path.join(here, "core/src/main/kotlin/com/shreyas/jim/core/Library.kt")).read()
    ids = re.findall(r'ex\("([a-z_]+)"', lib)
    assert set(MAP) <= set(ids), set(MAP) - set(ids)
    cat = {e["id"]: e for e in json.load(open(os.path.join(src, "data/catalog.json")))}
    assert set(MAP.values()) <= set(cat), set(MAP.values()) - set(cat)
    clips = [f"data/clips/{i}-male.bin" for i in MAP.values()]
    need(src, clips)
    rigs, gear = set(), set()
    for c in clips:
        h = header(os.path.join(src, c))
        rigs.add(h["rig"])
        gear |= {x for x in [h.get("stationary"), h.get("prop")] if x} | {p[0] for p in h.get("pieces") or []} | set(h.get("rigid") or [])
    more = ["data/skins/male.jpg", "data/equipment/gym3d-LICENSE.txt"] + [f"data/rigs/{r}.{x}" for r in rigs for x in ("json", "bin")] + [f"data/equipment/{g}.{x}" for g in gear for x in ("json", "bin")]
    need(src, more)
    shutil.rmtree(out, ignore_errors=True)
    for p in clips + more:
        d = os.path.join(out, p[5:])
        os.makedirs(os.path.dirname(d), exist_ok=True)
        shutil.copyfile(os.path.join(src, p), d)
    json.dump([cat[i] for i in MAP.values()], open(os.path.join(out, "catalog.json"), "w"), separators=(",", ":"))
    json.dump(MAP, open(os.path.join(out, "jim.json"), "w"), separators=(",", ":"))
    shutil.copyfile(os.path.join(src, "LICENSE"), os.path.join(out, "LICENSE.txt"))
    left = [i for i in ids if i not in MAP]
    size = sum(os.path.getsize(os.path.join(d, f)) for d, _, fs in os.walk(out) for f in fs)
    print(f"{len(MAP)} of {len(ids)} exercises, {len(rigs)} rigs, {len(gear)} pieces of equipment, {size / 1e6:.1f} MB; no demo for {left}")


main(sys.argv[1])
