"""Tests for save_tool.py: `python3 -m unittest discover -s tools` (Session62Test runs them too, and checks the results with the game's own SaveCodec)."""

import json
import os
import pty
import select
import stat
import subprocess
import sys
import tempfile
import time
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
TOOL = os.path.join(HERE, "save_tool.py")
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True
import save_tool  # noqa: E402

ZERO = ",".join(["0"] * 24)
BEAR = "\n".join([
    "v1", "name=Bearium%2C Jr", "class=TEDDY_GUARDIAN", "uid=0123456789ab", "level=22", "xp=500", "gold=1234",
    "passives=g1,g2,g4,g8,mc2,mk1", "ranks=mc2:3", "flask=2,1", "quest=COMPLETE,10,true", "nextItemId=9", "shards=77",
    "quest2=COMPLETE,12,true", "orbs=REGAL:2,EXALT:1", "waystones=OAKHAVEN,SUNKEN_ABBEY", "quest3=COMPLETE,14,true", "quest4=ACTIVE,3,false",
    "explored=BRIAR:1:abc", "future=something the tool has never heard of", "resume=OAKHAVEN",
    "item=worn;1;MAIN_HAND;RARE;20;Dread Maul;%s;FLAT_DAMAGE:20;Oak-Maul;2;14" % ZERO,
    "item=socket:jm;5;CROWN_RUNE;RARE;25;Crimson Valor Crown-Rune;%s;;Crimson Valor Crown-Rune;0;20;18" % ZERO,
    "item=bag;6;CROWN_RUNE;MAGIC;25;Emerald Gale Crown-Rune;%s;;Emerald Gale Crown-Rune;0;20;15" % ZERO,
]) + "\n"
CAT = "v1\nname=Sir Marmalade\nclass=PALADIN\nlevel=3\n"
STASH = "stash1\nitem=stash;1;RING;MAGIC;4;Band of Ténèbres;%s;;Gold Signet;0;10\n" % ZERO


def slurp(path, mode="rb"):
    with open(path, mode, **({} if "b" in mode else {"encoding": "utf-8"})) as f:
        return f.read()


class Files(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.addCleanup(self.dir.cleanup)
        self.path = os.path.join(self.dir.name, "saves.json")
        self.write({"hero_slot_1": BEAR, "hero_slot_3": CAT, "shared_stash": STASH})

    def write(self, store):
        with open(self.path, "w", encoding="utf-8") as f:
            json.dump({"format": "froddom-saves", "version": 1, "exported": "2026-12-23T00:00:00.000Z", "store": store}, f)

    def store(self, path=None):
        with open(path or self.path, encoding="utf-8") as f:
            root = json.load(f)
        self.assertEqual("froddom-saves", root["format"])
        return root["store"]

    def tool(self, *args, code=0, env=None, stdin=""):
        p = subprocess.run([sys.executable, TOOL] + list(args), input=stdin, capture_output=True, text=True, cwd=self.dir.name,
                           env=dict(os.environ, PYTHONIOENCODING="utf-8", TERM="dumb", **(env or {})))
        self.assertEqual(code, p.returncode, p.stdout + p.stderr)
        self.assertNotIn("Traceback", p.stderr)
        return p.stdout + p.stderr


class CommandLine(Files):
    def test_inspect(self):
        out = self.tool("inspect", self.path)
        for want in ("Slot 1: Bearium, Jr, Level 22 Teddy Bear Guardian", "King's Blighted Highroad", "iLvl 20 Rare", "Dread Maul +2 (Oak-Maul)", "8 of 21 points",
                     "Ironclad Bastion", "mc2 (3/3)", "Martial Socket", "amplifies 18%", "Emerald Gale", "Gold         1234", "Forge Shards 77", "Regal 2, Exalt 1",
                     "Slot 2: empty", "Slot 3: Sir Marmalade, Level 3", "Shared Stash: 1 item"):
            self.assertIn(want, out)

    def test_the_seen_town_hints_stay_in_the_file(self):
        self.write({"hero_slot_1": BEAR, "town_hints_seen": "UNSPENT_PASSIVES"})
        self.tool("edit", self.path, "--slot", "1", "--gold", "5")
        self.assertEqual("UNSPENT_PASSIVES", self.store()["town_hints_seen"])

    def test_the_deeds_stay_in_the_file_and_are_merged(self):
        deeds = "visions=moss_vault;beasts=GRIMFANG;classes=;feats=;unlocked="
        self.write({"hero_slot_1": BEAR, "account_deeds": deeds})
        self.tool("edit", self.path, "--slot", "1", "--gold", "5")
        self.assertEqual(deeds, self.store()["account_deeds"])
        self.assertEqual("visions=moss_vault;beasts=ABBOT_HOLLOWBONE,GRIMFANG;classes=;feats=JUICED_I;unlocked=",
                         save_tool.merge_deeds(deeds, "beasts=ABBOT_HOLLOWBONE;feats=JUICED_I"))

    def test_inspect_counts_stars_and_lenses(self):
        self.assertIn("Star Chart   none lit", self.tool("inspect", self.path))
        lens = "item=bag;9;STAR_LENS;NORMAL;22;Tier 1 Moss-Vault Vision Lens;%s;;Tier 1 Moss-Vault Vision Lens;0;0;0;moss_vault:" % ZERO
        self.write({"hero_slot_1": BEAR.rstrip("\n") + "\nchart=3;moss_vault,old_quarry\n" + lens + "\n"})
        out = self.tool("inspect", self.path)
        self.assertIn("Star Chart   2 stars lit", out)
        # Session 96: how each star was completed is a third field, and never counted as a star.
        self.write({"hero_slot_1": BEAR.rstrip("\n") + "\nchart=3;moss_vault,old_quarry;moss_vault:R\n"})
        self.assertIn("Star Chart   2 stars lit, 1 Magic and 1 Rare completions", self.tool("inspect", self.path))
        self.assertIn("1 of them Star-Lenses", out)

    def test_inspect_shows_the_apex(self):
        self.assertNotIn("Apex", self.tool("inspect", self.path))
        self.write({"hero_slot_1": BEAR.rstrip("\n") + "\napex=2;1;true\n"})
        self.assertIn("Apex         2 Star-Keys, Aetherion felled 1 time (Apex Conqueror)", self.tool("inspect", self.path))

    def test_a_hero_keeps_its_own_stash_tabs(self):
        out = self.tool("inspect", self.path)
        self.assertIn("Stash        1 of 4 personal tabs open, 0 items", out)
        kept = "item=stash:%d;%d;RING;MAGIC;4;Ring %d;" + ZERO + ";;Gold Signet;0;10\n"
        bear = BEAR + kept % (1, 41, 1) + kept % (3, 42, 3) + kept % (3, 43, 4)
        self.write({"hero_slot_1": bear, "shared_stash": STASH})
        out = self.tool("inspect", self.path)
        for want in ("personal tabs open, 3 items", "Tab 1            iLvl 4  Magic  Ring 1", "Tab 3            iLvl 4  Magic  Ring 4", "Shared Stash: 1 item", "Bag          1 item"):
            self.assertIn(want, out)
        self.tool("clone", self.path, "--slot", "1", "--new-name", "Two")
        self.tool("edit", self.path, "--slot", "1", "--act", "3")
        s = self.store()
        for slot in ("hero_slot_1", "hero_slot_2"):
            self.assertEqual({1: 1, 3: 2}, {t: len(i) for t, i in save_tool.Hero(s[slot]).stash.items()})
        self.assertEqual(STASH, s["shared_stash"], "the Shared tab is untouched, byte for byte")

    def test_each_act_finished_opens_a_tab(self):
        for act, tabs in ((1, 1), (2, 2), (3, 3), (4, 4)):
            h = save_tool.Hero(CAT)
            h.set_act(act)
            self.assertEqual(tabs, h.stash_tabs, act)
        for line, tabs in (("quest4=READY_TO_TURN_IN,16,true", 2), ("quest4=ACTIVE,3,false", 1), ("act4=true,COMPLETE,true,true,COMPLETE,true,true,ACTIVE,true", 4)):
            self.assertEqual(tabs, save_tool.Hero(CAT + line + "\n").stash_tabs, line)

    def test_clone_takes_the_first_free_slot(self):
        self.tool("clone", self.path, "--slot", "1", "--new-name", "Act Two Bear")
        s = self.store()
        self.assertEqual(BEAR, s["hero_slot_1"])
        copy = save_tool.Hero(s["hero_slot_2"])
        self.assertEqual("Act Two Bear", copy.name)
        self.assertRegex(copy.get("uid"), "^[0-9a-f]{12}$")
        self.assertNotEqual("0123456789ab", copy.get("uid"))
        self.assertIsNone(copy.get("explored"), "its maps are its own")
        same = [l for l in BEAR.splitlines() if not l.startswith(("name=", "uid=", "explored="))]
        self.assertEqual(same, [l for l in copy.lines if not l.startswith(("name=", "uid="))])
        self.assertTrue(os.path.exists(self.path + ".bak"))

    def test_clone_out_leaves_the_file_alone(self):
        before = slurp(self.path, "r")
        out = os.path.join(self.dir.name, "out.json")
        self.tool("clone", self.path, "--slot", "1", "--new-name", "Two", "--out", out)
        self.assertEqual({"hero_slot_1", "hero_slot_2", "hero_slot_3", "shared_stash"}, set(self.store(out)))
        self.tool("clone", self.path, "--slot", "1", "--new-name", "Alone", "--out", out, "--standalone")
        self.assertEqual({"hero_slot_1"}, set(self.store(out)))
        self.assertEqual(before, slurp(self.path, "r"))
        self.assertIn("needs --out", self.tool("clone", self.path, "--slot", "1", "--new-name", "Alone", "--standalone", code=1))

    def test_clone_refuses(self):
        self.assertIn("already", self.tool("clone", self.path, "--slot", "1", "--new-name", "sir marmalade", code=1))
        self.assertIn("16", self.tool("clone", self.path, "--slot", "1", "--new-name", "Far Too Long A Name", code=1))
        self.assertIn("letters", self.tool("clone", self.path, "--slot", "1", "--new-name", "a;b", code=1))
        self.assertIn("empty", self.tool("clone", self.path, "--slot", "2", "--new-name", "Nobody", code=1))
        self.write({"hero_slot_%d" % i: CAT for i in range(1, 7)})
        self.assertIn("All 6 slots", self.tool("clone", self.path, "--slot", "1", "--new-name", "Seventh", code=1))

    def test_edit(self):
        self.tool("edit", self.path, "--slot", "1", "--level", "30", "--act", "2", "--gold", "50000", "--shards", "500", "--orbs", "20")
        h = save_tool.Hero(self.store()["hero_slot_1"])
        self.assertEqual((30, "0", "50000", "500"), (h.level, h.get("xp"), h.get("gold"), h.get("shards")))
        self.assertEqual({o: 20 for o in save_tool.ORBS}, h.orbs)
        self.assertEqual("DEEPDELVE", h.get("resume"))
        self.assertTrue(h.get("act2").startswith("true,true,NOT_STARTED"))
        self.assertIn("COMPLETE", h.get("quest4"))
        self.assertIn("KINGS_HIGHROAD", h.ids("waystones"))
        self.assertEqual("something the tool has never heard of", h.get("future"))
        self.assertEqual(8, h.spent)
        self.assertEqual(3, len(h.items))

    def test_going_back_undoes_nothing(self):
        self.tool("edit", self.path, "--slot", "1", "--act", "3")
        self.tool("edit", self.path, "--slot", "1", "--act", "1")
        h = save_tool.Hero(self.store()["hero_slot_1"])
        self.assertEqual("OAKHAVEN", h.get("resume"))
        self.assertTrue(h.get("act3").startswith("true,"))
        self.assertEqual(",".join(save_tool.ACT2_DONE), h.get("act2"))

    def test_act_four_opens_with_the_spire_finished(self):
        self.tool("edit", self.path, "--slot", "1", "--level", "41", "--act", "4")
        h = save_tool.Hero(self.store()["hero_slot_1"])
        self.assertEqual("STARFALL_SANCTUM", h.get("resume"))
        self.assertEqual(",".join(save_tool.ACT3_DONE), h.get("act3"))
        self.assertEqual("true,NOT_STARTED,false,false,NOT_STARTED,false,false,NOT_STARTED,false", h.get("act4"))
        self.assertIn("SPIRE_SUMMIT", h.get("waystones"))

    def test_a_level_too_low_for_the_web_clears_it(self):
        self.assertIn("cleared", self.tool("edit", self.path, "--slot", "1", "--level", "5"))
        h = save_tool.Hero(self.store()["hero_slot_1"])
        self.assertEqual(0, h.spent)
        self.assertIsNone(h.get("ranks"))

    def test_edit_refuses(self):
        for args in (["--level", "51"], ["--level", "0"], ["--gold", "-1"], ["--shards", "99999999999"], []):
            self.tool("edit", self.path, "--slot", "1", *args, code=1)
        self.tool("edit", self.path, "--slot", "9", "--gold", "1", code=1)
        self.assertEqual(BEAR, self.store()["hero_slot_1"])

    def test_bad_files(self):
        for text in ("", "[]", "{}", '{"format":"froddom-saves","store":[]}', '{"hero_slot_1":5}'):
            with open(self.path, "w") as f:
                f.write(text)
            self.tool("inspect", self.path, code=1)
        self.tool("inspect", os.path.join(self.dir.name, "none.json"), code=1)
        self.write({"hero_slot_1": "v9 nonsense", "hero_slot_2": CAT})
        self.assertIn("Slot 1 is damaged", self.tool("inspect", self.path))

    def test_a_bare_browser_store_is_read_too(self):
        with open(self.path, "w") as f:
            json.dump({"slots_migrated": "1", "settings": "x", "hero_slot_2": CAT}, f)
        self.tool("edit", self.path, "--slot", "2", "--gold", "9")
        self.assertEqual({"hero_slot_2"}, set(self.store()))


class Terminal(Files):
    def test_line_by_line(self):
        out = self.tool("tui", self.path, stdin="3\ng\n999\nl\nabc\nc\nTwin\nw\nq\n")
        self.assertIn("not a whole number", out)
        s = self.store()
        self.assertEqual("999", save_tool.Hero(s["hero_slot_3"]).get("gold"))
        self.assertEqual("Twin", save_tool.Hero(s["hero_slot_2"]).name)

    def full_screen(self, rows, cols, keys):
        """Runs the TUI on a real pseudo-terminal of that size, pressing [keys] one at a time; returns what it drew."""
        import fcntl
        import struct
        import termios
        pid, fd = pty.fork()
        if pid == 0:
            os.environ["TERM"] = "xterm"
            os.environ.pop("LINES", None)
            os.environ.pop("COLUMNS", None)
            time.sleep(0.2)  # until the window has its size
            os.execv(sys.executable, [sys.executable, TOOL, "tui", self.path])
        fcntl.ioctl(fd, termios.TIOCSWINSZ, struct.pack("HHHH", rows, cols, 0, 0))
        drawn = b""

        def read(quiet, limit=10):
            nonlocal drawn
            end = time.time() + limit
            while time.time() < end and select.select([fd], [], [], quiet)[0]:
                try:
                    data = os.read(fd, 65536)
                except OSError:
                    return
                if not data:
                    return
                drawn += data

        while b"quit" not in drawn and select.select([fd], [], [], 10)[0]:
            read(0.1)
        for k in keys:
            os.write(fd, k)
            read(0.1)
        read(2)
        _, status = os.waitpid(pid, 0)
        os.close(fd)
        self.assertEqual(0, os.waitstatus_to_exitcode(status), drawn.decode("utf-8", "replace"))
        return drawn.decode("utf-8", "replace")

    def test_full_screen(self):
        out = self.full_screen(40, 120, [b"3", b"s", b"42\n", b"c", b"Copy Cat\n", b"w", b"q"])
        self.assertIn("\x1b[", out)
        s = self.store()
        self.assertEqual("42", save_tool.Hero(s["hero_slot_3"]).get("shards"))
        self.assertEqual("Copy Cat", save_tool.Hero(s["hero_slot_2"]).name)

    def test_a_small_window_falls_back_to_lines(self):
        out = self.full_screen(8, 40, [b"3\n", b"s\n", b"7\n", b"w\n", b"q\n"])
        self.assertIn("1-6 slot", out)
        self.assertEqual("7", save_tool.Hero(self.store()["hero_slot_3"]).get("shards"))


FAKE_ADB = r'''#!%s
"""An adb whose device is a folder."""
import os, sys
root = os.environ["FAKE_DEVICE"]
args = sys.argv[1:]
if args[0] == "-s":
    open(os.path.join(root, "serial"), "w").write(args[1])
    args = args[2:]
saved, tmp = os.path.join(root, "save.pb"), os.path.join(root, "tmp.pb")
if args[0] == "exec-out":
    sys.stdout.buffer.write(open(saved, "rb").read())
elif args[0] == "push":
    open(tmp, "wb").write(open(args[1], "rb").read())
elif "echo ok" in args[1]:
    print(open(os.path.join(root, "says")).read() if os.path.exists(os.path.join(root, "says")) else "ok")
elif " ls " in args[1]:
    if not os.path.exists(saved): sys.exit(1)
    print("there")
elif " cp " in args[1]:
    os.replace(tmp, saved)
''' % sys.executable


class Android(Files):
    def setUp(self):
        super().setUp()
        self.device = os.path.join(self.dir.name, "device")
        os.mkdir(self.device)
        adb = os.path.join(self.dir.name, "bin", "adb")
        os.mkdir(os.path.dirname(adb))
        with open(adb, "w") as f:
            f.write(FAKE_ADB)
        os.chmod(adb, os.stat(adb).st_mode | stat.S_IXUSR)
        self.env = {"PATH": os.path.dirname(adb) + os.pathsep + os.environ["PATH"], "FAKE_DEVICE": self.device}
        self.pb = os.path.join(self.device, "save.pb")

    def test_there_and_back(self):
        # The device holds a setting (kept), a number (kept as it is) and another hero (backed up, then replaced).
        old = {"settings": save_tool.chunk(5, b"sound:on"), "n": b"\x18\x07", "hero_slot_5": save_tool.chunk(5, CAT.encode())}
        with open(self.pb, "wb") as f:
            f.write(save_tool.write_preferences(old))
        out = self.tool("push-android", self.path, "--device", "emulator-9", env=self.env)
        self.assertIn("before-", out)
        now = save_tool.read_preferences(slurp(self.pb))
        self.assertEqual((old["settings"], old["n"]), (now["settings"], now["n"]))
        self.assertNotIn("hero_slot_5", now)
        self.assertEqual("1", save_tool.preference_strings(now)["slots_migrated"])
        kept = [f for f in os.listdir(self.dir.name) if "before-" in f]
        self.assertEqual({"hero_slot_5": CAT}, self.store(os.path.join(self.dir.name, kept[0])))
        self.assertEqual("emulator-9", slurp(os.path.join(self.device, "serial"), "r"))
        back = os.path.join(self.dir.name, "back.json")
        self.tool("pull-android", "--out", back, env=self.env)
        self.assertEqual(self.store(), self.store(back))

    def test_a_device_without_saves(self):
        self.assertIn("no saves", self.tool("pull-android", env=self.env, code=1))
        self.tool("push-android", self.path, env=self.env)
        self.assertEqual(BEAR, save_tool.device_saves(save_tool.read_preferences(slurp(self.pb)))["hero_slot_1"])

    def test_a_release_build_is_refused(self):
        with open(os.path.join(self.device, "says"), "w") as f:
            f.write("run-as: package not debuggable: com.example.froddom")
        self.assertIn("debug build", self.tool("pull-android", env=self.env, code=1))

    def test_a_single_hero_save_from_before_the_slots(self):
        prefs = {"hero_save_v1": save_tool.chunk(5, CAT.encode())}
        self.assertEqual({"hero_slot_1": CAT}, save_tool.device_saves(prefs))


if __name__ == "__main__":
    unittest.main()
