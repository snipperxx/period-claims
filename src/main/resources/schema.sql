CREATE TABLE IF NOT EXISTS source (
    id        VARCHAR(40) PRIMARY KEY,
    title     VARCHAR(300) NOT NULL,
    label     VARCHAR(80)  NOT NULL,
    citation  VARCHAR(500) NOT NULL,
    url       VARCHAR(300) NOT NULL,
    license   VARCHAR(80)  NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    sha256    CHAR(64)     NOT NULL
);

-- One line of a published table. raw keeps the line as it was, so every value can be traced back.
CREATE TABLE IF NOT EXISTS catalogue_row (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id   VARCHAR(40)      NOT NULL REFERENCES source (id) ON DELETE CASCADE,
    line_number INT              NOT NULL,
    object_name VARCHAR(60)      NOT NULL,
    ra          DOUBLE PRECISION NOT NULL,
    decl        DOUBLE PRECISION NOT NULL,
    type_label  VARCHAR(200),
    raw         VARCHAR(4000)    NOT NULL,
    UNIQUE (source_id, line_number)
);
CREATE INDEX IF NOT EXISTS catalogue_row_decl ON catalogue_row (decl);

-- A row can state several periods, for example one per filter or per method.
CREATE TABLE IF NOT EXISTS period_claim (
    row_id      BIGINT           NOT NULL REFERENCES catalogue_row (id) ON DELETE CASCADE,
    method      VARCHAR(40)      NOT NULL,
    period_days DOUBLE PRECISION NOT NULL,
    PRIMARY KEY (row_id, method)
);
