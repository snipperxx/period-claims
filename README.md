# Period claims

Many stars change their brightness with a fixed period, and several sky surveys publish lists of them. For the same
star these lists often give different periods. This program loads published catalogues into one database, keeps every
line as it was published, and shows side by side what the sources say about a position on the sky.

![An eclipsing binary star with two different published periods](docs/star.png)

In this example two tables give 1.4747 days and three give half of it. The folded light curve shows two eclipses of
different depth in one period, so the longer one fits this star.

## Start

You need JDK 21 and Maven. The data is in the repository and the database is a local file, so nothing has to be
installed or downloaded apart from the Maven dependencies.

```
mvn spring-boot:run
```

Then open <http://localhost:8080>. The first start imports about 50,000 lines in a few seconds.

| Task | Command |
|---|---|
| run the tests | `mvn verify` |
| use another port | `mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8090` |
| start with an empty database | stop the program and delete the folder `var` |

## What it does

- imports CSV and fixed-width tables that are described in [data/sources.json](data/sources.json), without new code
- imports a source again when its file or its description has changed, and removes sources that are no longer listed
- stores periods together with the method they come from, and the original line
- searches by source, type, name and period, and lists everything around a position
- folds a light curve with any of the published periods

It does not decide which lines belong to the same star, and it does not judge which period is right.

## REST interface

| Request | Answer |
|---|---|
| `GET /api/sources` | the sources with reference, licence and checksum |
| `GET /api/types` | all type labels used by the sources |
| `GET /api/rows?source=&type=&name=&minPeriod=&maxPeriod=&page=` | catalogue lines, 50 per page |
| `GET /api/rows/{id}` | one line with its original text |
| `GET /api/cone?ra=&dec=&radius=` | lines and light curves around a position (degrees, radius in arcseconds) |
| `GET /api/light-curves/{id}` | the measurements of one light curve |

## Code

| Place | Task |
|---|---|
| `Sky` | distances on the sky |
| `catalogue/TableReader` | one table line → name, position, type, periods |
| `catalogue/CatalogueImporter` | keeps the database in line with `sources.json` |
| `catalogue/CatalogueStore` | all SQL |
| `lightcurve/LightCurveFiles` | light curves from the data directory |
| `web/ApiController` | the REST interface |
| `src/main/resources/static` | the web page, without a build step |
| `tools/make_samples.py` | how the samples in `data` were cut out of the published files |

## Licence

The code is under the [MIT licence](LICENSE). The data has its own licences, see [data/README.md](data/README.md);
the Gaia table may not be used commercially.
