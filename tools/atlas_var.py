"""Cuts data/atlas-var.csv out of the ATLAS-VAR object table (FITS, 7.5 GB), reading it as a stream.

    python tools/atlas_var.py SOURCE data/atlas-var.csv [--rows N]

SOURCE is the downloaded file or its address
https://archive.stsci.edu/hlsps/atlas-var/hlsp_atlas-var_atlas_ccd_all_cyan-orange_dr1_object.fits
Lines whose CLASS is "dubious" are left out; values stay as published.
"""
import argparse
import csv
import struct
import urllib.request

RA, DEC = (240, 255), (30, 50)
COLUMNS = ["ATO_ID", "ra", "dec", "CLASS", "fp_LSperiod", "fp_period", "fp_lngfitper", "fp_min_o", "fp_max_o",
           "prob_dubious", "ddcSTAT", "proxSTAT", "df_numdet"]
SIZES = {"D": 8, "E": 4, "J": 4, "K": 8, "I": 2, "B": 1, "A": 1, "L": 1}


def header(stream):
    """Reads FITS header blocks until END and returns the keywords."""
    cards = {}
    while True:
        block = stream.read(2880).decode("ascii")
        for i in range(0, 2880, 80):
            key, value = block[i:i + 8].strip(), block[i + 10:i + 80].split("/")[0].strip().strip("'").strip()
            if key == "END":
                return cards
            cards[key] = value


def layout(cards):
    """Byte offset and format of every column of the binary table."""
    fields, offset = {}, 0
    for n in range(1, int(cards["TFIELDS"]) + 1):
        form = cards[f"TFORM{n}"]
        count, code = int(form[:-1] or 1), form[-1]
        fields[cards[f"TTYPE{n}"]] = (offset, count, code)
        offset += count * SIZES[code]
    return fields


def value(row, field):
    offset, count, code = field
    if code == "A":
        return row[offset:offset + count].decode("ascii").strip("\0 ")
    number = struct.unpack_from({"D": ">d", "E": ">f", "J": ">i", "K": ">q", "I": ">h", "B": ">B"}[code], row, offset)[0]
    return repr(number) if isinstance(number, float) else str(number)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source")
    parser.add_argument("target")
    parser.add_argument("--rows", type=int, help="stop after this many rows of the table, for a quick test")
    arguments = parser.parse_args()
    stream = (urllib.request.urlopen(arguments.source) if "://" in arguments.source
              else open(arguments.source, "rb"))
    with stream:
        header(stream)  # the primary header has no data
        cards = header(stream)
        fields = layout(cards)
        width, total = int(cards["NAXIS1"]), int(cards["NAXIS2"])
        ra, dec, kind = fields["ra"], fields["dec"], fields["CLASS"]
        with open(arguments.target, "w", newline="", encoding="ascii") as out:
            writer = csv.writer(out, lineterminator="\n")
            writer.writerow(COLUMNS)
            for _ in range(min(total, arguments.rows or total)):
                row = stream.read(width)
                if (RA[0] <= struct.unpack_from(">d", row, ra[0])[0] < RA[1]
                        and DEC[0] <= struct.unpack_from(">d", row, dec[0])[0] < DEC[1]
                        and value(row, kind) != "dubious"):
                    writer.writerow(value(row, fields[c]) for c in COLUMNS)


if __name__ == "__main__":
    main()
