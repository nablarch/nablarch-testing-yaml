package nablarch.test.core.reader;

import nablarch.core.dataformat.DataRecord;
import nablarch.core.dataformat.FieldDefinition;
import nablarch.core.dataformat.LayoutDefinition;
import nablarch.core.dataformat.RecordDefinition;
import nablarch.test.core.db.BasicDefaultValues;
import nablarch.test.core.db.DbInfo;
import nablarch.test.core.db.TableData;
import nablarch.test.core.db.TestTable;
import nablarch.test.core.file.DataFile;
import nablarch.test.core.file.FixedLengthFile;
import nablarch.test.core.messaging.MessagePool;
import nablarch.test.core.messaging.RequestTestingMessagePool;
import nablarch.test.core.util.interpreter.TestDataInterpreter;
import nablarch.test.support.SystemRepositoryResource;
import nablarch.test.support.db.helper.DatabaseTestRunner;
import nablarch.test.support.db.helper.VariousDbTestHelper;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.CoreMatchers.is;
import static org.junit.Assert.assertThat;

/**
 * データの種類（{@link DataType}）ごとに、YAML 形式用のパーサ（{@link YamlTestDataParser}）が、
 * 同じ意味の Excel を Excel 形式用のパーサ（{@link BasicTestDataParser}）で読んだ結果と同じ結果を返すことを確かめる。
 *
 * <p>
 * YAML 側の入力は {@code YamlDataTypeOracleTest/allDataTypes.yaml} に手書きする。
 * Excel 側の入力は {@link BodyExcelOracle} でテストの中で組み立てる。変換ツールは使わない。
 * 1 種類につき 1 シートとし、シート名を YAML のグループ ID・ID と同じにしてある。
 * </p>
 *
 * <p>
 * 比べるのは、パーサの戻り値の中身（テーブルの値、レコードの値、FW 制御ヘッダなど）と、
 * ファイル・電文のレイアウト（ディレクティブと、レコードごとのフィールドの名前・位置・型・長さ）である。
 * </p>
 *
 * <p>
 * {@link #coversAllDataTypes()} は、{@link DataType} の値（{@link DataType#DEFAULT} を除く）がすべて
 * このクラスで確かめられていることを確かめる。本体がデータの種類を増やすと失敗するので、
 * そのときは YAML 形式の対応と、このクラスのテストを足すこと。
 * </p>
 */
@RunWith(DatabaseTestRunner.class)
public class YamlDataTypeOracleTest {

    @ClassRule
    public static SystemRepositoryResource repositoryResource = new SystemRepositoryResource("unit-test.xml");

    /** YAML 側のテストデータのベースディレクトリ。 */
    private static final String YAML_DIR = "src/test/java/nablarch/test/core/reader/";

    /** YAML 側のテストデータのリソース名。 */
    private static final String YAML_RESOURCE = "YamlDataTypeOracleTest/allDataTypes";

    /**
     * Excel 側のブック名。本体の静的なキャッシュはディレクトリ名とリソース名をキーに持つため、
     * ほかのテストと重ならない名前にする。
     */
    private static final String ORACLE_BOOK = "YamlDataTypeOracleTest";

    /**
     * このクラスで確かめているデータの種類。テストを足したら、ここにも足すこと。
     */
    private static final EnumSet<DataType> COVERED = EnumSet.of(
            DataType.SETUP_TABLE_DATA,
            DataType.EXPECTED_TABLE_DATA,
            DataType.EXPECTED_COMPLETED,
            DataType.LIST_MAP,
            DataType.SETUP_FIXED,
            DataType.SETUP_VARIABLE,
            DataType.EXPECTED_FIXED,
            DataType.EXPECTED_VARIABLE,
            DataType.MESSAGE,
            DataType.EXPECTED_REQUEST_HEADER_MESSAGES,
            DataType.EXPECTED_REQUEST_BODY_MESSAGES,
            DataType.RESPONSE_HEADER_MESSAGES,
            DataType.RESPONSE_BODY_MESSAGES);

    /** テーブルのカラム名（準備データ）。 */
    private static final String[] SETUP_COLUMNS = {
            "PK_COL1", "PK_COL2", "VARCHAR2_COL", "NUMBER_COL", "NUMBER_COL2", "DATE_COL", "TIMESTAMP_COL"};

    /** Excel 側の oracle。1 度だけ組み立てて、すべてのテストで使う。 */
    private static BodyExcelOracle oracle;

    private YamlTestDataParser sut;

    @BeforeClass
    public static void beforeClass() {
        VariousDbTestHelper.createTable(TestTable.class);
    }

    @Before
    public void before() {
        DbInfo dbInfo = repositoryResource.getComponent("dbInfo");
        if (oracle == null) {
            oracle = buildOracleBook(repositoryResource.<List<TestDataInterpreter>>getComponent("interpreters"));
            // TableData はカラムの型を DbInfo で解決するため、Excel 形式用のパーサにも設定する。
            oracle.parser().setDbInfo(dbInfo);
        }
        sut = new YamlTestDataParser();
        sut.setDbInfo(dbInfo);
        sut.setDefaultValues(new BasicDefaultValues());
        sut.setInterpreters(DocumentedYamlInterpreters.forTestData());
    }

    /**
     * Excel 側のブックを組み立てて書き出す。
     *
     * @param interpreters Excel 形式用のパーサに設定するインタープリタ
     * @return 書き出したブック
     */
    private static BodyExcelOracle buildOracleBook(List<TestDataInterpreter> interpreters) {
        BodyExcelOracle book = new BodyExcelOracle(ORACLE_BOOK, interpreters);

        book.row("ST", "SETUP_TABLE[ST]=TEST_TABLE");
        book.row("ST", SETUP_COLUMNS);
        book.row("ST", "00001", "1", "a1", "10", "1.5", "20100101", "20100101123456");
        book.row("ST", "00002", "2", "a2", "20", "2.5", "20100102", "20100102123456");

        book.row("ET", "EXPECTED_TABLE[ET]=TEST_TABLE");
        book.row("ET", "PK_COL1", "PK_COL2", "VARCHAR2_COL", "NUMBER_COL");
        book.row("ET", "00003", "3", "b1", "30");

        book.row("EC", "EXPECTED_COMPLETE_TABLE[EC]=TEST_TABLE");
        book.row("EC", "PK_COL1", "PK_COL2", "VARCHAR2_COL");
        book.row("EC", "00004", "4", "c1");

        book.row("LM", "LIST_MAP=LM");
        book.row("LM", "KEY1", "KEY2");
        book.row("LM", "k11", "k12");
        book.row("LM", "k21", "k22");

        fixedFileSheet(book, "SF", "SETUP_FIXED[SF]=work/sf.dat", new String[][] {{"abc", "de"}, {"fgh", "ij"}});
        variableFileSheet(book, "SV", "SETUP_VARIABLE[SV]=work/sv.csv",
                new String[][] {{"abc", "de"}, {"fgh", "ij"}});
        fixedFileSheet(book, "EF", "EXPECTED_FIXED[EF]=work/ef.dat", new String[][] {{"klm", "no"}});
        variableFileSheet(book, "EV", "EXPECTED_VARIABLE[EV]=work/ev.csv", new String[][] {{"klm", "no"}});

        book.row("MS", "MESSAGE=MS");
        book.row("MS", "text-encoding", "Windows-31J");
        book.row("MS", "requestId", "RQ001");
        book.row("MS", "userId", "user01");
        book.row("MS", "resultCode", "${systemTime}");
        book.row("MS", "BODY", "FIELD1", "FIELD2");
        book.row("MS", "", "半角", "半角");
        book.row("MS", "", "5", "3");
        book.row("MS", "", "abc", "de");

        sendSyncSheet(book, "QH", "EXPECTED_REQUEST_HEADER_MESSAGES[QH]=RQ001", "HEADER",
                new String[] {"REQUEST_ID", "USER_ID"}, new String[] {"5", "6"}, "RQ001", "user01");
        sendSyncSheet(book, "QB", "EXPECTED_REQUEST_BODY_MESSAGES[QB]=RQ001", "BODY",
                new String[] {"FIELD1", "FIELD2"}, new String[] {"5", "3"}, "abc", "de");
        sendSyncSheet(book, "RH", "RESPONSE_HEADER_MESSAGES[RH]=RQ001", "HEADER",
                new String[] {"STATUS"}, new String[] {"3"}, "200");
        sendSyncSheet(book, "RB", "RESPONSE_BODY_MESSAGES[RB]=RQ001", "BODY",
                new String[] {"FIELD1", "FIELD2"}, new String[] {"5", "3"}, "xyz", "uv");
        return book.write();
    }

    /** 固定長ファイルのシートを組み立てる。データ行の先頭の列は空にする。 */
    private static void fixedFileSheet(BodyExcelOracle book, String name, String typeCell, String[][] rows) {
        book.row(name, typeCell);
        book.row(name, "text-encoding", "Windows-31J");
        book.row(name, "record-separator", "CRLF");
        book.row(name, "DATA", "FIELD1", "FIELD2");
        book.row(name, "", "半角", "半角");
        book.row(name, "", "5", "3");
        for (String[] row : rows) {
            book.row(name, "", row[0], row[1]);
        }
    }

    /** 可変長ファイルのシートを組み立てる。可変長は長さの行を持たない。データ行の先頭の列は空にする。 */
    private static void variableFileSheet(BodyExcelOracle book, String name, String typeCell, String[][] rows) {
        book.row(name, typeCell);
        book.row(name, "text-encoding", "UTF-8");
        book.row(name, "field-separator", ",");
        book.row(name, "record-separator", "CRLF");
        book.row(name, "DATA", "FIELD1", "FIELD2");
        book.row(name, "", "半角", "半角");
        for (String[] row : rows) {
            book.row(name, "", row[0], row[1]);
        }
    }

    /** 同期送信の電文のシートを組み立てる。データ行の先頭の列は連番（No 列）にする。 */
    private static void sendSyncSheet(BodyExcelOracle book, String name, String typeCell, String recordType,
                                      String[] fieldNames, String[] lengths, String... values) {
        book.row(name, typeCell);
        book.row(name, "text-encoding", "Windows-31J");
        book.row(name, prepend(recordType, fieldNames));
        String[] types = new String[fieldNames.length];
        Arrays.fill(types, "半角");
        book.row(name, prepend("", types));
        book.row(name, prepend("", lengths));
        book.row(name, prepend("1", values));
    }

    /** 配列の先頭に 1 つ値を足す。 */
    private static String[] prepend(String head, String[] tail) {
        String[] result = new String[tail.length + 1];
        result[0] = head;
        System.arraycopy(tail, 0, result, 1, tail.length);
        return result;
    }

    // ========================================================================
    // データの種類の網羅
    // ========================================================================

    /**
     * {@link DataType} の値（{@link DataType#DEFAULT} を除く）が、すべてこのクラスで確かめられていること。
     *
     * <p>
     * 本体がデータの種類を増やすと、このテストが失敗する。YAML 形式の対応と、このクラスのテストを足すこと。
     * </p>
     */
    @Test
    public void coversAllDataTypes() {
        EnumSet<DataType> all = EnumSet.allOf(DataType.class);
        all.remove(DataType.DEFAULT);
        assertThat(COVERED, is(all));
    }

    // ========================================================================
    // テーブル
    // ========================================================================

    /** {@link DataType#SETUP_TABLE_DATA}（Excel のデータタイプ {@code SETUP_TABLE}）: 準備データのテーブルが、Excel 形式と同じ結果になること。 */
    @Test
    public void setupTable() {
        assertSameTables("ST",
                oracle.parser().getSetupTableData(oracle.dir(), oracle.resource("ST"), "ST"),
                sut.getSetupTableData(YAML_DIR, YAML_RESOURCE, "ST"));
    }

    /** {@link DataType#EXPECTED_TABLE_DATA}（Excel のデータタイプ {@code EXPECTED_TABLE}）: 期待値のテーブルが、Excel 形式と同じ結果になること。 */
    @Test
    public void expectedTable() {
        assertSameTables("ET",
                oracle.parser().getExpectedTableData(oracle.dir(), oracle.resource("ET"), "ET"),
                sut.getExpectedTableData(YAML_DIR, YAML_RESOURCE, "ET"));
    }

    /**
     * {@link DataType#EXPECTED_COMPLETED}（Excel のデータタイプ {@code EXPECTED_COMPLETE_TABLE}）: 書いていないカラムをデフォルト値で補う期待値のテーブルが、
     * Excel 形式と同じ結果になること。
     */
    @Test
    public void expectedCompleteTable() {
        assertSameTables("EC",
                oracle.parser().getExpectedTableData(oracle.dir(), oracle.resource("EC"), "EC"),
                sut.getExpectedTableData(YAML_DIR, YAML_RESOURCE, "EC"));
    }

    // ========================================================================
    // LIST_MAP
    // ========================================================================

    /** {@link DataType#LIST_MAP}（Excel のデータタイプ {@code LIST_MAP}）: リストマップが、Excel 形式と同じ結果になること。 */
    @Test
    public void listMap() {
        List<Map<String, String>> expected = oracle.parser().getListMap(oracle.dir(), oracle.resource("LM"), "LM");
        List<Map<String, String>> actual = sut.getListMap(YAML_DIR, YAML_RESOURCE, "LM");

        assertThat("LM: 件数", expected.size(), is(2));
        assertThat("LM: 件数", actual.size(), is(expected.size()));
        for (int i = 0; i < expected.size(); i++) {
            assertThat("LM: " + i + " 件目のキーの並び", new ArrayList<String>(actual.get(i).keySet()),
                    is(new ArrayList<String>(expected.get(i).keySet())));
            assertThat("LM: " + i + " 件目", actual.get(i), is(expected.get(i)));
        }
    }

    // ========================================================================
    // ファイル
    // ========================================================================

    /** {@link DataType#SETUP_FIXED}（Excel のデータタイプ {@code SETUP_FIXED}）: 準備データの固定長ファイルが、Excel 形式と同じ結果になること。 */
    @Test
    public void setupFixed() {
        assertSameFiles("SF",
                oracle.parser().getSetupFile(oracle.dir(), oracle.resource("SF"), "SF"),
                sut.getSetupFile(YAML_DIR, YAML_RESOURCE, "SF"));
    }

    /** {@link DataType#SETUP_VARIABLE}（Excel のデータタイプ {@code SETUP_VARIABLE}）: 準備データの可変長ファイルが、Excel 形式と同じ結果になること。 */
    @Test
    public void setupVariable() {
        assertSameFiles("SV",
                oracle.parser().getSetupFile(oracle.dir(), oracle.resource("SV"), "SV"),
                sut.getSetupFile(YAML_DIR, YAML_RESOURCE, "SV"));
    }

    /** {@link DataType#EXPECTED_FIXED}（Excel のデータタイプ {@code EXPECTED_FIXED}）: 期待値の固定長ファイルが、Excel 形式と同じ結果になること。 */
    @Test
    public void expectedFixed() {
        assertSameFiles("EF",
                oracle.parser().getExpectedFile(oracle.dir(), oracle.resource("EF"), "EF"),
                sut.getExpectedFile(YAML_DIR, YAML_RESOURCE, "EF"));
    }

    /** {@link DataType#EXPECTED_VARIABLE}（Excel のデータタイプ {@code EXPECTED_VARIABLE}）: 期待値の可変長ファイルが、Excel 形式と同じ結果になること。 */
    @Test
    public void expectedVariable() {
        assertSameFiles("EV",
                oracle.parser().getExpectedFile(oracle.dir(), oracle.resource("EV"), "EV"),
                sut.getExpectedFile(YAML_DIR, YAML_RESOURCE, "EV"));
    }

    // ========================================================================
    // 電文
    // ========================================================================

    /** {@link DataType#MESSAGE}（Excel のデータタイプ {@code MESSAGE}）: 電文（FW 制御ヘッダを含む）が、Excel 形式と同じ結果になること。 */
    @Test
    public void message() {
        MessagePool expected = oracle.parser().getMessage(oracle.dir(), oracle.resource("MS"), "MS");
        MessagePool actual = sut.getMessage(YAML_DIR, YAML_RESOURCE, "MS");

        Map<String, String> expectedFwHeader = fwHeaderOf(expected);
        assertThat("MS: FW 制御ヘッダ（Excel 形式）", expectedFwHeader.get("requestId"), is("RQ001"));
        assertThat("MS: FW 制御ヘッダの特殊記法が展開されること（Excel 形式）",
                expectedFwHeader.get("resultCode").equals("${systemTime}"), is(false));
        assertThat("MS: FW 制御ヘッダ", fwHeaderOf(actual), is(expectedFwHeader));
        assertSameLayout("MS", sourceOf(expected).createLayout(), sourceOf(actual).createLayout());
        assertSameRecords("MS", messagesOf(expected), messagesOf(actual));
    }

    /** {@link DataType#EXPECTED_REQUEST_HEADER_MESSAGES}（Excel のデータタイプ {@code EXPECTED_REQUEST_HEADER_MESSAGES}）: 要求電文のヘッダの期待値が、Excel 形式と同じ結果になること。 */
    @Test
    public void expectedRequestHeaderMessages() {
        assertSameSendSyncMessages("QH", DataType.EXPECTED_REQUEST_HEADER_MESSAGES);
    }

    /** {@link DataType#EXPECTED_REQUEST_BODY_MESSAGES}（Excel のデータタイプ {@code EXPECTED_REQUEST_BODY_MESSAGES}）: 要求電文の本文の期待値が、Excel 形式と同じ結果になること。 */
    @Test
    public void expectedRequestBodyMessages() {
        assertSameSendSyncMessages("QB", DataType.EXPECTED_REQUEST_BODY_MESSAGES);
    }

    /** {@link DataType#RESPONSE_HEADER_MESSAGES}（Excel のデータタイプ {@code RESPONSE_HEADER_MESSAGES}）: 応答電文のヘッダが、Excel 形式と同じ結果になること。 */
    @Test
    public void responseHeaderMessages() {
        assertSameSendSyncMessages("RH", DataType.RESPONSE_HEADER_MESSAGES);
    }

    /** {@link DataType#RESPONSE_BODY_MESSAGES}（Excel のデータタイプ {@code RESPONSE_BODY_MESSAGES}）: 応答電文の本文が、Excel 形式と同じ結果になること。 */
    @Test
    public void responseBodyMessages() {
        assertSameSendSyncMessages("RB", DataType.RESPONSE_BODY_MESSAGES);
    }

    // ========================================================================
    // ヘルパー
    // ========================================================================

    /**
     * テーブルの一覧が、Excel 形式と同じであることを確かめる。
     *
     * @param caseName ケース名
     * @param expected Excel 形式用のパーサの結果
     * @param actual   YAML 形式用のパーサの結果
     */
    private static void assertSameTables(String caseName, List<TableData> expected, List<TableData> actual) {
        assertThat(caseName + ": テーブルの数（Excel 形式）", expected.size(), is(1));
        assertThat(caseName + ": テーブルの数", actual.size(), is(expected.size()));
        TableData e = expected.get(0);
        TableData a = actual.get(0);
        assertThat(caseName + ": テーブル名", a.getTableName(), is(e.getTableName()));
        assertThat(caseName + ": カラム名", Arrays.asList(a.getColumnNames()), is(Arrays.asList(e.getColumnNames())));
        assertThat(caseName + ": 行数", a.size(), is(e.size()));
        for (int i = 0; i < e.size(); i++) {
            for (String column : e.getColumnNames()) {
                assertThat(caseName + ": " + i + " 行目の " + column, a.getValue(i, column), is(e.getValue(i, column)));
            }
        }
    }

    /**
     * ファイルの一覧が、Excel 形式と同じであることを確かめる。
     *
     * @param caseName ケース名
     * @param expected Excel 形式用のパーサの結果
     * @param actual   YAML 形式用のパーサの結果
     */
    private static void assertSameFiles(String caseName, List<DataFile> expected, List<DataFile> actual) {
        assertThat(caseName + ": ファイルの数（Excel 形式）", expected.size(), is(1));
        assertThat(caseName + ": ファイルの数", actual.size(), is(expected.size()));
        DataFile e = expected.get(0);
        DataFile a = actual.get(0);
        assertThat(caseName + ": ファイルの種類", a.getClass(), is((Object) e.getClass()));
        assertThat(caseName + ": パス", a.getPath(), is(e.getPath()));
        assertSameLayout(caseName, e.createLayout(), a.createLayout());
        assertSameRecords(caseName, e.toDataRecords(), a.toDataRecords());
    }

    /**
     * 同期送信の電文が、Excel 形式と同じであることを確かめる。
     *
     * @param caseName ケース名（グループ ID）
     * @param dataType データの種類
     */
    private void assertSameSendSyncMessages(String caseName, DataType dataType) {
        String groupId = "[" + caseName + "]";
        List<RequestTestingMessagePool> expected =
                oracle.parser().getSendSyncMessage(oracle.dir(), oracle.resource(caseName), groupId, dataType);
        List<RequestTestingMessagePool> actual = sut.getSendSyncMessage(YAML_DIR, YAML_RESOURCE, groupId, dataType);

        assertThat(caseName + ": 電文の数（Excel 形式）", expected.size(), is(1));
        assertThat(caseName + ": 電文の数", actual.size(), is(expected.size()));
        assertThat(caseName + ": リクエスト ID", actual.get(0).getRequestId(), is(expected.get(0).getRequestId()));
        assertSameLayout(caseName, sourceOf(expected.get(0)).createLayout(), sourceOf(actual.get(0)).createLayout());
        assertSameRecords(caseName, expected.get(0).getExpectedMessageList(), actual.get(0).getExpectedMessageList());
    }

    /**
     * レコードの一覧が、Excel 形式と同じであることを確かめる。
     *
     * @param caseName ケース名
     * @param expected Excel 形式用のパーサの結果
     * @param actual   YAML 形式用のパーサの結果
     */
    private static void assertSameRecords(String caseName, List<DataRecord> expected, List<DataRecord> actual) {
        assertThat(caseName + ": レコードがあること（Excel 形式）", expected.isEmpty(), is(false));
        assertThat(caseName + ": レコードの数", actual.size(), is(expected.size()));
        for (int i = 0; i < expected.size(); i++) {
            DataRecord e = expected.get(i);
            DataRecord a = actual.get(i);
            assertThat(caseName + ": " + i + " 件目のレコードの種類", a.getRecordType(), is(e.getRecordType()));
            assertThat(caseName + ": " + i + " 件目のフィールド名", new ArrayList<String>(a.keySet()),
                    is(new ArrayList<String>(e.keySet())));
            for (Map.Entry<String, Object> field : e.entrySet()) {
                assertThat(caseName + ": " + i + " 件目の " + field.getKey(), a.get(field.getKey()), is(field.getValue()));
            }
        }
    }

    /**
     * レイアウト（ディレクティブと、レコードごとのフィールドの名前・位置・型・長さ）が、Excel 形式と同じであることを確かめる。
     *
     * @param caseName ケース名
     * @param expected Excel 形式用のパーサの結果のレイアウト
     * @param actual   YAML 形式用のパーサの結果のレイアウト
     */
    private static void assertSameLayout(String caseName, LayoutDefinition expected, LayoutDefinition actual) {
        assertThat(caseName + ": ディレクティブ", actual.getDirective(), is(expected.getDirective()));
        assertThat(caseName + ": レコードの定義があること（Excel 形式）", expected.getRecords().isEmpty(), is(false));
        assertThat(caseName + ": レコードの定義の数", actual.getRecords().size(), is(expected.getRecords().size()));
        for (int i = 0; i < expected.getRecords().size(); i++) {
            RecordDefinition e = expected.getRecords().get(i);
            RecordDefinition a = actual.getRecords().get(i);
            String record = caseName + ": レコード " + e.getTypeName();
            assertThat(record + " の種類", a.getTypeName(), is(e.getTypeName()));
            assertThat(record + " のフィールドの数", a.getFields().size(), is(e.getFields().size()));
            for (int j = 0; j < e.getFields().size(); j++) {
                FieldDefinition ef = e.getFields().get(j);
                FieldDefinition af = a.getFields().get(j);
                String field = record + " の " + j + " 番目のフィールド";
                assertThat(field + " の名前", af.getName(), is(ef.getName()));
                assertThat(field + " の位置", af.getPosition(), is(ef.getPosition()));
                // 長さは型の引数に含まれる（getSize() はレイアウトの初期化前には呼べない）。
                assertThat(field + " の型と長さ", convertorSettingsOf(af), is(convertorSettingsOf(ef)));
            }
        }
    }

    /** フィールドの型と、その引数（長さなど）を、比べられる形で取り出す。 */
    private static Map<String, List<Object>> convertorSettingsOf(FieldDefinition field) {
        Map<String, List<Object>> result = new LinkedHashMap<String, List<Object>>();
        for (Map.Entry<String, Object[]> e : field.getConvertorSettingList().entrySet()) {
            result.put(e.getKey(), Arrays.asList(e.getValue()));
        }
        return result;
    }

    /** 電文の本文の器（固定長ファイル）を取り出す（本体は取り出す API を持たないため、リフレクションで読む）。 */
    private static FixedLengthFile sourceOf(MessagePool pool) {
        try {
            Field f = MessagePool.class.getDeclaredField("source");
            f.setAccessible(true);
            return (FixedLengthFile) f.get(pool);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 電文の本文のレコードを取り出す。 */
    private static List<DataRecord> messagesOf(MessagePool pool) {
        return ((RequestTestingMessagePool) pool).getExpectedMessageList();
    }

    /** 電文の FW 制御ヘッダを取り出す（本体は取り出す API を持たないため、リフレクションで読む）。 */
    @SuppressWarnings("unchecked")
    private static Map<String, String> fwHeaderOf(MessagePool pool) {
        try {
            Field f = MessagePool.class.getDeclaredField("fwHeader");
            f.setAccessible(true);
            return (Map<String, String>) f.get(pool);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
