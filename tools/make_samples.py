"""Cuts the sample tables in data/ out of the published files. Only needed to make the samples again.

    python tools/make_samples.py DOWNLOADS data

DOWNLOADS must hold
  Table2.txt.zip                         https://doi.org/10.5281/zenodo.3886372
  17_16_prediction_xgb_dnn_fields.zip    https://doi.org/10.5281/zenodo.14155156
  gaia_*.csv                             results of the queries in tools/gaia_dr4.adql
data/atlas-var.csv is made by tools/atlas_var.py.
Lines and values stay as published. The script only selects lines and, for wide tables, columns.
"""
import csv
import io
import sys
import zipfile
from collections import defaultdict
from math import cos, hypot, radians
from pathlib import Path

RA, DEC = (240, 255), (30, 50)
MATCH_ARCSEC = 3
SCOPE_COLUMNS = ["_id", "ra", "dec", "period", "field", "ccd", "quad", "filter", "vnv_dnn", "vnv_xgb", "pnp_dnn",
                 "pnp_xgb", "rrlyr_dnn", "rrlyr_xgb", "e_dnn", "e_xgb", "ea_dnn", "ea_xgb", "eb_dnn", "eb_xgb", "ew_dnn",
                 "ew_xgb", "dscu_dnn", "dscu_xgb", "rscvn_dnn", "rscvn_xgb", "lpv_dnn", "lpv_xgb"]
GAIA_COLUMNS = ["source_id", "ra", "dec", "label", "rr_fundamental_period", "rr_first_overtone_period",
                "eclipsing_frequency", "rotation_period", "short_timescale_frequency", "long_period_frequency"]


def inside(ra, dec):
    return RA[0] <= ra < RA[1] and DEC[0] <= dec < DEC[1]


class Positions:
    """Stars by declination, to ask whether one is close to a position."""

    def __init__(self):
        self.cells = defaultdict(list)

    def add(self, ra, dec):
        self.cells[int(dec * 200)].append((ra, dec))

    def near(self, ra, dec):
        cell = int(dec * 200)
        return any(hypot((ra - a) * cos(radians(dec)), dec - d) * 3600 <= MATCH_ARCSEC
                   for c in (cell - 1, cell, cell + 1) for a, d in self.cells[c])


def ztf(source, target, stars):
    with zipfile.ZipFile(source) as z, io.TextIOWrapper(z.open("Table2.txt"), encoding="ascii") as lines, \
            open(target, "w", encoding="ascii", newline="\n") as out:
        for line in lines:
            if line.startswith("ZTFJ") and inside(float(line[30:39]), float(line[40:49])):
                out.write(line.rstrip("\r\n") + "\n")
                stars.add(float(line[30:39]), float(line[40:49]))


def gaia(folder, target, stars):
    rows = {}

    def read(name):
        for r in csv.DictReader(open(folder / name, encoding="utf-8")):
            if inside(float(r["ra"]), float(r["dec"])):
                yield rows.setdefault(r["source_id"], dict.fromkeys(GAIA_COLUMNS, "") | {
                    "source_id": r["source_id"], "ra": r["ra"], "dec": r["dec"]}), r

    for row, r in read("gaia_rrlyrae.csv"):
        row["label"] = r["best_classification"]
        row["rr_fundamental_period"], row["rr_first_overtone_period"] = r["pf"], r["p1_o"]
    for row, r in read("gaia_eclipsing.csv"):
        row["label"] = row["label"] or r["sample_classification"]
        row["eclipsing_frequency"] = r["frequency"]
    for row, r in read("gaia_rotation.csv"):
        row["rotation_period"] = r["best_rotation_period"]
    for row, r in read("gaia_short_timescale.csv"):
        row["short_timescale_frequency"] = r["frequency"]
    for row, r in read("gaia_long_period.csv"):
        row["long_period_frequency"] = r["model_phot_frequency"].strip("()").split(",")[0]  # the main one
    with open(target, "w", encoding="ascii", newline="") as out:
        writer = csv.DictWriter(out, GAIA_COLUMNS, lineterminator="\n")
        writer.writeheader()
        for row in sorted(rows.values(), key=lambda r: float(r["ra"])):
            if not any(row[c] for c in GAIA_COLUMNS[4:]):
                continue  # listed, but without a period
            writer.writerow(row)
            stars.add(float(row["ra"]), float(row["dec"]))


def scope(source, target, stars):
    """The catalogue has a line for every light curve of the survey; keep those at stars of the other tables."""
    with zipfile.ZipFile(source) as z, open(target, "w", encoding="ascii", newline="\n") as out:
        out.write(",".join(SCOPE_COLUMNS) + "\n")
        for name in sorted(n for n in z.namelist() if n.endswith(".csv")):
            with io.TextIOWrapper(z.open(name), encoding="ascii") as lines:
                header = next(lines).strip().split(",")
                wanted = [header.index(c) for c in SCOPE_COLUMNS]
                ra, dec = header.index("ra"), header.index("dec")
                for line in lines:
                    v = line.rstrip("\n").split(",")
                    if inside(float(v[ra]), float(v[dec])) and stars.near(float(v[ra]), float(v[dec])):
                        out.write(",".join(v[i] for i in wanted) + "\n")


if __name__ == "__main__":
    downloads, data = Path(sys.argv[1]), Path(sys.argv[2])
    known = Positions()
    ztf(downloads / "Table2.txt.zip", data / "ztf-periodic.txt", known)
    gaia(downloads, data / "gaia-dr4.csv", known)
    scope(downloads / "17_16_prediction_xgb_dnn_fields.zip", data / "ztf-scope.csv", known)
