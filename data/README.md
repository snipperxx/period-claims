# Data

All tables cover the same part of the sky: right ascension 240° to 255°, declination 30° to 50°.

| File | Content | Source | Licence |
|---|---|---|---|
| `ztf-periodic.txt` | 2,147 periodic variable stars | Chen et al. 2020, table 2 | CC BY 4.0 |
| `ztf-scope.csv` | 26,621 light curves with a period, at stars of the other two tables | SCoPe v1.1.5 | CC BY 4.0 |
| `gaia-dr4.csv` | 19,885 stars with at least one period | Gaia DR4 variability tables | CC BY-NC 3.0 IGO |
| `atlas-var.csv` | 1,213 stars that ATLAS considers variable | Heinze et al. 2018, ATLAS-VAR DR1 | CC BY 4.0 |
| `light-curves/` | 161 light curves of 82 stars in the g and r filters | ZTF data release 24 | CC0 |

## Changes to the originals

- `ztf-periodic.txt`: only the lines of this part of the sky, unchanged.
- `ztf-scope.csv`: only light curves within 3″ of a star in the other tables, and 28 of the columns. The lines come
  from the survey fields 679, 722 and 723, so a part of the area is missing.
- `gaia-dr4.csv`: five Gaia tables joined by `source_id`. Frequencies are per day, as in the original. Of the long-period
  table only the main frequency is kept. The queries are in [tools/gaia_dr4.adql](../tools/gaia_dr4.adql).
- `atlas-var.csv`: only lines whose `CLASS` is not `dubious` (12,746 of 13,959 in this area are), and 13 of the
  columns. Made with [tools/atlas_var.py](../tools/atlas_var.py).
- `light-curves/`: measurements with bit 15 of `catflags` were removed and magnitudes rounded to 0.0001 mag.

## What the periods mean

| Source | Method | Meaning |
|---|---|---|
| Chen 2020 | adopted, g filter, r filter | the period the authors chose, and the one of each filter |
| SCoPe | light curve | found automatically for a single light curve, for every object, also for constant stars |
| ATLAS-VAR | long-period fit, short-period fit, Lomb-Scargle | the master period of a Fourier fit with long periods; if that fit was not good enough, the one of a fit with short periods; and the first period from the periodogram, before both fits |
| Gaia DR4 | RR Lyrae, eclipsing binary, rotation, short timescale, long period | results of separate programs, so one star can have several |

In ATLAS-VAR the classes CBH and DBH mean that the period given is half the orbital period of the binary star,
CBF and DBF that it is the full one, and MPULSE and MSINE that it covers several cycles
(Heinze et al. 2018, section 4).

SCoPe has a line for every light curve. A star has several, because it is measured in different filters and fields. The
columns ending in `_dnn` and `_xgb` are probabilities from its two classifiers, for example `vnv` for "variable".

## Credits

- X. Chen et al., *The Zwicky Transient Facility Catalog of Periodic Variable Stars*, ApJS 249, 18 (2020),
  [doi:10.5281/zenodo.3886372](https://doi.org/10.5281/zenodo.3886372)
- B. F. Healy et al., *The ZTF Source Classification Project. III. A Catalog of Variable Sources*, ApJS 272, 14 (2024),
  [doi:10.5281/zenodo.14155156](https://doi.org/10.5281/zenodo.14155156)
- A. N. Heinze et al., *A First Catalog of Variable Stars Measured by the Asteroid Terrestrial-impact Last Alert System
  (ATLAS)*, AJ 156, 241 (2018), [doi:10.17909/T9H98D](https://doi.org/10.17909/T9H98D)
- This work has made use of data from the European Space Agency (ESA) mission
  [Gaia](https://www.cosmos.esa.int/gaia), processed by the
  [Gaia Data Processing and Analysis Consortium](https://www.cosmos.esa.int/web/gaia/dpac/consortium) (DPAC).
- ZTF light curves: [doi:10.26131/IRSA598](https://doi.org/10.26131/IRSA598), served by the
  [NASA/IPAC Infrared Science Archive](https://irsa.ipac.caltech.edu/Missions/ztf.html)
