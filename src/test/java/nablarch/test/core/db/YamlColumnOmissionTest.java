package nablarch.test.core.db;

import nablarch.core.db.connection.TransactionManagerConnection;
import nablarch.test.Assertion;
import nablarch.test.core.reader.DocumentedYamlInterpreters;
import nablarch.test.core.reader.YamlTestDataParser;
import nablarch.test.core.util.interpreter.TestDataInterpreter;
import nablarch.test.support.SystemRepositoryResource;
import nablarch.test.support.db.helper.DatabaseTestRunner;
import nablarch.test.support.db.helper.TargetDb;
import nablarch.test.support.db.helper.VariousDbTestHelper;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@code ntf-testdata-yaml-schema.json} の {@code properties.expected_tables}・
 * {@code properties.expected_complete_tables}・
 * {@code $defs.table_data.properties.rows} の description が述べる
 * 「カラムの省略」の挙動を、YAML ファイルを経由した実経路（{@link YamlTestDataParser} →
 * {@link TableData} → {@link Assertion}）で固定する。
 *
 * <p>
 * カラムの省略には2種類あり、扱いが異なる。
 * (1) カラム名決定行に無いカラム（全ての行で省略した場合のほか、カラム名決定行より
 * 後ろの行にだけ書いた場合もこれに当たる）。
 * (2) カラム名決定行にはあるが個々の行で省略したカラム（値 null として保持される）。
 * </p>
 */
@RunWith(DatabaseTestRunner.class)
public class YamlColumnOmissionTest {

    @ClassRule
    public static SystemRepositoryResource repositoryResource =
            new SystemRepositoryResource("unit-test.xml");

    private static final String DIR = "src/test/java/nablarch/test/core/db/";
    private static final String RES = "YamlColumnOmissionTest/omission";

    private YamlTestDataParser sut;

    @BeforeClass
    public static void beforeClass() {
        VariousDbTestHelper.createTable(TestTable.class);
    }

    @Before
    public void before() {
        DbInfo dbInfo = repositoryResource.getComponent("dbInfo");
        List<TestDataInterpreter> interpreters = DocumentedYamlInterpreters.forTestData();
        sut = new YamlTestDataParser();
        sut.setDbInfo(dbInfo);
        sut.setDefaultValues(new BasicDefaultValues());
        sut.setInterpreters(interpreters);
        VariousDbTestHelper.delete(TestTable.class);
    }

    // ------------------------------------------------------------------ util

    private void setUp(String groupId) {
        final List<TableData> tables = sut.getSetupTableData(DIR, RES, groupId);
        assertThat("setup グループが1件取れること: " + groupId, tables.size(), is(1));
        new TransactionTemplateInternal(DbAccessTestSupport.DB_TRANSACTION_FOR_TEST) {
            @Override
            protected void doInTransaction(TransactionManagerConnection conn) {
                for (TableData t : tables) {
                    t.deleteData(conn);
                }
                for (TableData t : tables) {
                    t.insertData(conn);
                }
            }
        }.execute();
    }

    private TableData expected(String groupId) {
        List<TableData> l = sut.getExpectedTableData(DIR, RES, groupId);
        assertThat("expected グループが1件取れること: " + groupId, l.size(), is(1));
        return l.get(0);
    }

    /** YAML 経路を通さずに DB へ 1 行入れる（期待値側だけを変異させたときに検知できるようにするため）。 */
    private static void seed(String pk1, long pk2, String varchar2, long number) {
        VariousDbTestHelper.insert(new TestTable(pk1, pk2, varchar2, number,
                new java.math.BigDecimal("0"), new java.sql.Date(0L), new java.sql.Timestamp(0L),
                " ", " ".toCharArray(), new byte[10], Boolean.FALSE));
    }

    /** PK と VARCHAR2_COL 以外を BasicDefaultValues と同じ値にした 1 行を DB へ入れる。 */
    private static void seedAllDefaults(String pk1, long pk2, String varchar2) {
        seed(pk1, pk2, varchar2, 0L);
    }

    /** 生の JDBC で 1 カラムを読む。NULL は Java null で返る。 */
    private static Object raw(String pk1, String col) throws Exception {
        try (Connection c = VariousDbTestHelper.getNativeConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT " + col + " FROM TEST_TABLE WHERE PK_COL1 = ?")) {
            ps.setString(1, pk1);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue("行が存在すること pk=" + pk1, rs.next());
                return rs.getObject(1);
            }
        }
    }

    private static void exec(String sql) throws Exception {
        try (Connection c = VariousDbTestHelper.getNativeConnection();
             Statement st = c.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    private static boolean assertionFires(TableData expected) {
        try {
            Assertion.assertTableEquals("YamlColumnOmissionTest", expected);
            return false;
        } catch (AssertionError e) {
            return true;
        }
    }

    // ------------------------------------------------------------- (1) の挙動

    /** (1): カラム名決定行に無い（全ての行で省略した）カラムはカラム名の集合に入らない。 */
    @Test
    public void allRowOmittedColumnIsNotInColumnNames() {
        List<TableData> tables = sut.getSetupTableData(DIR, RES, "s1");
        String[] cols = tables.get(0).getColumnNames();
        assertThat("YAML に書いた 6 カラムだけになること: " + Arrays.toString(cols), cols.length, is(6));
        assertThat("全行で省略した VARCHAR2_COL が入らないこと",
                Arrays.asList(cols).contains("VARCHAR2_COL"), is(false));
        assertThat(Arrays.asList(cols).contains("NULL_COL"), is(false));
        assertThat(Arrays.asList(cols).contains("BOOL_COL"), is(false));
    }

    /**
     * (1) の別ケース: カラム名決定行より後ろの行にしか無いキーもカラム名の集合に入らず、
     * その行に書いた値は捨てられてデフォルト値が INSERT される。
     */
    @Test
    public void keyOnlyInLaterRowIsIgnoredAndItsValueIsDiscarded() throws Exception {
        List<String> cols = Arrays.asList(
                sut.getSetupTableData(DIR, RES, "s7").get(0).getColumnNames());
        assertThat("2行目にしか無い VARCHAR2_COL はカラム名に入らないこと: " + cols,
                cols.contains("VARCHAR2_COL"), is(false));
        setUp("s7");
        assertThat("2行目に書いた \"LATER\" は捨てられデフォルト値になること",
                raw("00002", "VARCHAR2_COL"), is((Object) " "));
    }

    /**
     * カラム名は空エントリ（{@code {}}）除去のあとに残った先頭行のキーだけで決まる。
     * 行の並びだけが違うと (1)/(2) の帰属が変わる。
     *
     * <p>
     * s4a／s4b はいずれも先頭が空エントリ（{@code {}}）で、続く 2 行の並びだけが違う。
     * 空エントリが行として残ればデータ行は 3 件になり、カラム名の決定に使われればカラム名は
     * 0 件になるので、行数とカラム名の並びの両方でその除去を押さえる。
     * </p>
     */
    @Test
    public void columnNamesDependOnRowOrderAfterBlankRowRemoval() {
        TableData s4a = sut.getSetupTableData(DIR, RES, "s4a").get(0);
        TableData s4b = sut.getSetupTableData(DIR, RES, "s4b").get(0);
        assertThat("s4a: 先頭の空エントリ（{}）は行として取り除かれ、データ行は 2 件になること",
                s4a.size(), is(2));
        assertThat("s4b: 先頭の空エントリ（{}）は行として取り除かれ、データ行は 2 件になること",
                s4b.size(), is(2));

        List<String> a = Arrays.asList(s4a.getColumnNames());
        List<String> b = Arrays.asList(s4b.getColumnNames());
        assertThat("s4a: カラム名は空エントリの次にある最初のキーを持つ行のキーで決まること: " + a,
                a, is(Arrays.asList("PK_COL1", "PK_COL2", "VARCHAR2_COL", "NUMBER_COL",
                        "NUMBER_COL2", "DATE_COL", "TIMESTAMP_COL")));
        assertThat("s4b: 同じく最初のキーを持つ行のキーで決まること: " + b,
                b, is(Arrays.asList("PK_COL1", "PK_COL2", "NUMBER_COL",
                        "NUMBER_COL2", "DATE_COL", "TIMESTAMP_COL")));
        assertThat("s4a は VARCHAR2_COL を含むこと", a.contains("VARCHAR2_COL"), is(true));
        assertThat("s4b は VARCHAR2_COL を含まないこと", b.contains("VARCHAR2_COL"), is(false));
        assertThat("並びが違えばカラム名集合が変わること", a, is(not(b)));
    }

    /** 上記の帰結: 同じ値を書いても行の並びで INSERT される値が変わる。 */
    @Test
    public void insertedValueDependsOnRowOrder() throws Exception {
        setUp("s4a");
        assertThat("s4a: 1行目は AAA", raw("00001", "VARCHAR2_COL"), is((Object) "AAA"));
        assertThat("s4a: 2行目は (2) なので NULL", raw("00002", "VARCHAR2_COL"), is(nullValue()));

        setUp("s4b");
        assertThat("s4b: VARCHAR2_COL はカラム名に無いので AAA と書いても捨てられデフォルト値になる",
                raw("00001", "VARCHAR2_COL"), is((Object) " "));
        assertThat("s4b: 00002 もデフォルト値", raw("00002", "VARCHAR2_COL"), is((Object) " "));
    }

    /** (1): setup_tables でデフォルト値が補完されて INSERT される（FK ブロックの数値型 "0" を含む）。 */
    @Test
    public void setupFillsDefaultForAllRowOmittedColumn() throws Exception {
        setUp("s1");
        assertThat("可変長文字はデフォルト \" \"", raw("00001", "VARCHAR2_COL"), is((Object) " "));
        assertThat("NULL_COL もデフォルト \" \"", raw("00001", "NULL_COL"), is((Object) " "));
        // BOOL_COL は Oracle/DB2 では数値型で作られ raw 読みでは数値 0 が返るため、エンティティ経由で
        // 読んで Boolean false を確かめる（nablarch-testing の TableDataTest と同じ考え方）。
        assertThat("Boolean はデフォルト false",
                VariousDbTestHelper.findById(TestTable.class, "00001", 1L).boolCol, is(false));

        setUp("s0");
        assertThat("数値型はデフォルト 0", raw("00001", "NUMBER_COL").toString(), is("0"));
    }

    /** (1): expected_tables で比較対象に入らない。 */
    @Test
    public void expectedTablesIgnoresAllRowOmittedColumn() {
        seed("00001", 1L, "ZZZ", 7L);   // DB の VARCHAR2_COL は "ZZZ"
        assertThat("VARCHAR2_COL を書かない e1 は通ること", assertionFires(expected("e1")), is(false));
        assertThat("VARCHAR2_COL を書いた e1b は落ちること（比較が効いている証拠）",
                assertionFires(expected("e1b")), is(true));
    }

    /** (1): expected_complete_tables でデフォルト値補完のうえ全カラム比較される。 */
    @Test
    public void expectedCompleteTablesFillsDefaultAndComparesAllColumns() throws Exception {
        seedAllDefaults("00001", 1L, " ");   // PK 以外は BasicDefaultValues と同じ値
        TableData c1 = expected("c1");
        assertThat("fillDefaultValues で DB 全カラムになること", c1.getColumnNames().length, is(11));
        assertThat("補完された NUMBER_COL は \"0\"", c1.getValue(0, "NUMBER_COL").toString(), is("0"));
        assertThat("デフォルト同士なので通ること", assertionFires(c1), is(false));

        // 全カラム比較であることの反証: 書いていないカラムを1つだけ変えると落ちること
        exec("UPDATE TEST_TABLE SET NUMBER_COL = 99 WHERE PK_COL1 = '00001'");
        assertThat("省略カラムを変えると落ちること", assertionFires(expected("c1")), is(true));
    }

    // ------------------------------------------------------------- (2) の挙動

    /** (2): カラム名決定行にあり個々の行で省略したカラムは、値 null として保持される（キー自体は無くならない）。 */
    @Test
    public void rowLevelOmittedColumnStaysInColumnNames() {
        List<TableData> tables = sut.getSetupTableData(DIR, RES, "s2");
        TableData td = tables.get(0);
        assertThat(Arrays.asList(td.getColumnNames()).contains("VARCHAR2_COL"), is(true));
        assertThat("1行目は値を持つこと", td.getValue(0, "VARCHAR2_COL"), is((Object) "AAA"));
        assertThat("2行目は null になること", td.getValue(1, "VARCHAR2_COL"), is(nullValue()));
    }

    /** (2): NULL 許容カラムでは、setup_tables はデフォルト値補完を行わず NULL を INSERT する。 */
    @Test
    public void setupInsertsNullForRowLevelOmittedNullableColumn() throws Exception {
        setUp("s2");
        assertThat("1行目は値どおり", raw("00001", "VARCHAR2_COL"), is((Object) "AAA"));
        assertThat("2行目は NULL（デフォルト \" \" ではない）",
                raw("00002", "VARCHAR2_COL"), is(nullValue()));
    }

    /**
     * s3（NOT NULL カラム {@code NUMBER_COL} を 2 行目で省略）を投入し、INSERT 失敗で送出される
     * 原因 {@link SQLException} を取り出す。{@code getCause} の連鎖に加え、SQLException 固有の
     * linked chain（{@code getNextException}）も辿る。DB2 はバッチ例外本体の SQLState が {@code null}
     * で、実際の制約違反は {@code getNextException} の先にあるため。固定フィクスチャ s3 では NOT NULL
     * 違反のみが起きるので、最初に SQLState を持つ {@link SQLException} を制約違反として返す。
     */
    private SQLException setupS3AndGetConstraintViolation() {
        try {
            setUp("s3");
        } catch (RuntimeException e) {
            for (Throwable t = e; t != null; t = t.getCause()) {
                if (t instanceof SQLException) {
                    for (SQLException se = (SQLException) t; se != null; se = se.getNextException()) {
                        if (se.getSQLState() != null) {
                            return se;
                        }
                    }
                }
            }
            throw new AssertionError("INSERT 失敗の原因に SQLState を持つ SQLException が見つからない: " + e, e);
        }
        throw new AssertionError("NOT NULL カラム(NUMBER_COL)に NULL を INSERT したのに例外が出なかった");
    }

    /**
     * (2): NOT NULL カラムでは、補完されず NULL のまま INSERT が試みられ失敗する（H2/PostgreSQL/DB2）。
     *
     * <p>
     * NOT NULL 違反であることを SQLState {@code 23502}（SQL 標準。null 値の挿入違反）で判定する。
     * Oracle/SQL Server は NOT NULL も他制約も一律 SQLState {@code 23000} に集約し SQLState では
     * NOT NULL 単独を特定できないため、別メソッドに分けエラーコードで判定する。
     * </p>
     */
    @Test
    @TargetDb(include = {TargetDb.Db.H2, TargetDb.Db.POSTGRE_SQL, TargetDb.Db.DB2})
    public void setupFailsWithSqlState23502WhenRowLevelOmittedColumnIsNotNull() {
        assertThat("NOT NULL 違反の SQLState は 23502 であること",
                setupS3AndGetConstraintViolation().getSQLState(), is("23502"));
    }

    /**
     * (2) の Oracle 版: NOT NULL 違反は {@code ORA-01400}（エラーコード {@code 1400}）になる。
     * SQLState は {@code 23000} に集約されるため、Nablarch の {@code OracleDialect} が一意制約違反を
     * エラーコードで見分けるのと同様、エラーコードで判定する。
     */
    @Test
    @TargetDb(include = {TargetDb.Db.ORACLE})
    public void setupFailsWithErrorCode1400WhenRowLevelOmittedColumnIsNotNull() {
        assertThat("NOT NULL 違反の Oracle エラーコードは 1400 であること",
                setupS3AndGetConstraintViolation().getErrorCode(), is(1400));
    }

    /**
     * (2) の SQL Server 版: NOT NULL 違反はエラーコード {@code 515} になる。
     * SQLState は {@code 23000} に集約されるため、Nablarch の {@code SqlServerDialect} が一意制約違反を
     * エラーコードで見分けるのと同様、エラーコードで判定する。
     */
    @Test
    @TargetDb(include = {TargetDb.Db.SQL_SERVER})
    public void setupFailsWithErrorCode515WhenRowLevelOmittedColumnIsNotNull() {
        assertThat("NOT NULL 違反の SQL Server エラーコードは 515 であること",
                setupS3AndGetConstraintViolation().getErrorCode(), is(515));
    }

    /**
     * (2) の例外: Boolean 型カラムは NULL を扱えず {@link NullPointerException} になる
     * （{@code TableData#insertData} が {@code row.getBoolean(columnName)} の結果を
     * unboxing してバインドするため）。NOT NULL 制約の有無に関わらず起きる
     * （{@code BOOL_COL} は NULL 許容カラムである）。
     *
     * <p>
     * この NPE は {@code BOOL_COL} が JDBC の BOOLEAN／BIT 型にマッピングされ、NTF が {@code Boolean}
     * として扱う DB（H2・PostgreSQL・SQL Server）で成立する。一方 Oracle・DB2 では {@code BOOL_COL}
     * が数値型（{@code NUMBER}／{@code SMALLINT}）で作られ NTF が数値として扱うため、この経路を通らない
     * （1 行目の {@code BOOL_COL: "true"} を数値へ変換できず {@link NumberFormatException} になる）。
     * したがって {@link TargetDb} で Oracle・DB2 を除外する。
     * </p>
     */
    @Test
    @TargetDb(exclude = {TargetDb.Db.ORACLE, TargetDb.Db.DB2})
    public void setupThrowsNpeWhenRowLevelOmittedColumnIsBoolean() {
        try {
            setUp("s8");
            fail("Boolean 型カラムの行内省略で NullPointerException が出なかった");
        } catch (NullPointerException e) {
            assertTrue("NPE は TableData#insertData の Boolean unboxing 由来であること: " + e,
                    Arrays.stream(e.getStackTrace()).anyMatch(
                            f -> "nablarch.test.core.db.TableData".equals(f.getClassName())
                                    && "insertData".equals(f.getMethodName())));
        }
    }

    /**
     * (2) の例外は「行ごとの省略」に限らない: Boolean 型カラムにクォートなし小文字 {@code null} を
     * 明示した場合（省略ではなく明示的な記述）も同じ NullPointerException になる。
     * これは rows の description にある「行ごとに省略せず値を明示すること」という助言が、読み手が null を明示することで
     * 満たしてしまえる書き方になっており、その場合も NPE を防げないことの実証である。
     *
     * <p>
     * {@link #setupThrowsNpeWhenRowLevelOmittedColumnIsBoolean()} と同じく、この NPE は
     * {@code BOOL_COL} を {@code Boolean} として扱う DB（H2・PostgreSQL・SQL Server）で成立する。
     * Oracle・DB2 では {@code BOOL_COL} が数値型で作られ、{@code BOOL_COL: null} は例外にならず NULL が
     * INSERT されるため、{@link TargetDb} で Oracle・DB2 を除外する。
     * </p>
     */
    @Test
    @TargetDb(exclude = {TargetDb.Db.ORACLE, TargetDb.Db.DB2})
    public void setupThrowsNpeWhenBooleanColumnIsExplicitNull() {
        try {
            setUp("s10");
            fail("Boolean 型カラムに明示的な null を書いても NullPointerException が出なかった");
        } catch (NullPointerException e) {
            assertTrue("NPE は TableData#insertData の Boolean unboxing 由来であること: " + e,
                    Arrays.stream(e.getStackTrace()).anyMatch(
                            f -> "nablarch.test.core.db.TableData".equals(f.getClassName())
                                    && "insertData".equals(f.getMethodName())));
        }
    }

    /**
     * クォート付き {@code "null"} は Java null にならないため (2) の例外に当たらない: YAML 形式用のインタープリタは
     * NullInterpreter を含まないため、クォート付き {@code "null"} は文字列のまま Boolean 型カラムへ
     * 渡され、NullPointerException にならずに INSERT できる。クォートなし小文字 {@code null} を明示した
     * 場合（{@code setupThrowsNpeWhenBooleanColumnIsExplicitNull}）との違いを固定する。
     *
     * <p>
     * Oracle・DB2 では {@code BOOL_COL} が数値型（{@code NUMBER}／{@code SMALLINT}）で作られ NTF が
     * 数値として扱うため、クォート付き {@code "null"} を数値へ変換できず {@link NumberFormatException}
     * になる。本ケースの対象外として {@link TargetDb} で Oracle・DB2 を除外する。
     * </p>
     */
    @Test
    @TargetDb(exclude = {TargetDb.Db.ORACLE, TargetDb.Db.DB2})
    public void setupSucceedsWhenBooleanColumnIsQuotedNullString() throws Exception {
        // When: NullPointerException にならずに INSERT できること
        setUp("s11");

        // Then: Java null ではない値が INSERT されること
        assertThat("クォート付き \"null\" は Java null にならないこと",
                raw("00001", "BOOL_COL"), is((Object) Boolean.FALSE));
    }

    /**
     * (2) と「クォートなしの null を明示した場合」は同じ扱いになる
     * （{@code YamlSection} の値解決を通ると、キー省略も {@code COL: null} も同じ Java null になる）。
     */
    @Test
    public void rowLevelOmittedColumnIsEquivalentToExplicitNull() throws Exception {
        setUp("s2");   // 2行目は VARCHAR2_COL を省略
        Object omitted = raw("00002", "VARCHAR2_COL");

        VariousDbTestHelper.delete(TestTable.class);
        setUp("s9");   // 2行目は VARCHAR2_COL: null を明示
        Object explicitNull = raw("00002", "VARCHAR2_COL");

        assertThat("行内省略も明示的な null も同じ結果（NULL）になること",
                omitted, is(explicitNull));
        assertThat(explicitNull, is(nullValue()));
    }

    /** (2): expected_tables では期待値 null として比較される（比較対象から外れない）。 */
    @Test
    public void expectedTablesComparesRowLevelOmittedColumnAsNull() throws Exception {
        // DB は YAML 経路を通さずに直接作る（期待値側の変異を検知できるようにするため）
        seed("00001", 1L, "AAA", 7L);
        seed("00002", 2L, null, 8L);
        assertThat("DB が NULL なら通ること", assertionFires(expected("e2")), is(false));

        exec("UPDATE TEST_TABLE SET VARCHAR2_COL = 'XXX' WHERE PK_COL1 = '00002'");
        assertThat("DB を非 NULL にすると落ちること（比較対象から外れていない証拠）",
                assertionFires(expected("e2")), is(true));
    }

    /** (2): expected_complete_tables でも補完されず null のまま比較される。 */
    @Test
    public void expectedCompleteTablesKeepsRowLevelOmittedColumnNull() throws Exception {
        // DB は YAML 経路を通さずに直接作る（PK と VARCHAR2_COL 以外は BasicDefaultValues と同じ値）
        seedAllDefaults("00001", 1L, "AAA");
        seedAllDefaults("00002", 2L, null);
        assertThat("2行目 VARCHAR2_COL は NULL であること", raw("00002", "VARCHAR2_COL"), is(nullValue()));

        TableData c2 = expected("c2");
        assertThat("fillDefaultValues 後も 11 カラム", c2.getColumnNames().length, is(11));
        assertThat("(2) のカラムは補完されず null のまま", c2.getValue(1, "VARCHAR2_COL"), is(nullValue()));
        assertThat("(1) のカラムは補完される", c2.getValue(1, "NUMBER_COL").toString(), is("0"));
        assertThat("null 同士なので通ること", assertionFires(c2), is(false));

        exec("UPDATE TEST_TABLE SET VARCHAR2_COL = ' ' WHERE PK_COL1 = '00002'");
        assertThat("DB を \" \"（デフォルト値）にすると落ちること = 補完されていない証拠",
                assertionFires(expected("c2")), is(true));
    }
}
