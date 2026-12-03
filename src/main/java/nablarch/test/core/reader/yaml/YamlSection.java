package nablarch.test.core.reader.yaml;

import nablarch.test.core.reader.DataType;
import nablarch.test.core.util.interpreter.BinaryFileInterpreter;
import nablarch.test.core.util.interpreter.InterpretationContext;
import nablarch.test.core.util.interpreter.TestDataInterpreter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * YAML 形式のテストデータのセクションキー・フィールドキーの定数と、共通の処理を持つ。
 *
 * <p>
 * テーブル系セクション（{@code setup_tables}／{@code expected_tables}／
 * {@code expected_complete_tables}）と {@code list_maps} の行について、次の 3 つの規則を持つ。
 * </p>
 * <ul>
 *   <li>何を行とみなすか — {@link #dropBlankRows(List)}</li>
 *   <li>カラム名をどの行から決めるか — {@link #resolveColumns(List)}</li>
 *   <li>どのカラム名を、値として使わないマーカーカラムとみなすか — {@link #isMarker(String)}</li>
 * </ul>
 *
 * @author kiyotis
 */
public final class YamlSection {

    // ========================================================================
    // セクションキー定数
    // ========================================================================

    /** {@code setup_tables} セクションのキー */
    public static final String KEY_SETUP_TABLES = "setup_tables";
    /** {@code expected_tables} セクションのキー */
    public static final String KEY_EXPECTED_TABLES = "expected_tables";
    /** {@code expected_complete_tables} セクションのキー */
    public static final String KEY_EXPECTED_COMPLETE_TABLES = "expected_complete_tables";
    /** {@code list_maps} セクションのキー */
    public static final String KEY_LIST_MAPS = "list_maps";
    /** {@code setup_files} セクションのキー */
    public static final String KEY_SETUP_FILES = "setup_files";
    /** {@code expected_files} セクションのキー */
    public static final String KEY_EXPECTED_FILES = "expected_files";
    /** {@code messages} セクションのキー */
    public static final String KEY_MESSAGES = "messages";
    /** {@code expected_request_header_messages} セクションのキー */
    public static final String KEY_EXPECTED_REQUEST_HEADER_MESSAGES = "expected_request_header_messages";
    /** {@code expected_request_body_messages} セクションのキー */
    public static final String KEY_EXPECTED_REQUEST_BODY_MESSAGES = "expected_request_body_messages";
    /** {@code response_header_messages} セクションのキー */
    public static final String KEY_RESPONSE_HEADER_MESSAGES = "response_header_messages";
    /** {@code response_body_messages} セクションのキー */
    public static final String KEY_RESPONSE_BODY_MESSAGES = "response_body_messages";

    // ========================================================================
    // フィールドキー定数
    // ========================================================================

    /** エントリの {@code group_id} フィールドのキー */
    public static final String FIELD_GROUP_ID = "group_id";
    /** エントリの {@code id} フィールドのキー */
    public static final String FIELD_ID = "id";
    /** エントリの {@code table} フィールドのキー */
    public static final String FIELD_TABLE = "table";
    /** エントリ・レコードの {@code rows} フィールドのキー */
    public static final String FIELD_ROWS = "rows";
    /** エントリの {@code path} フィールドのキー */
    public static final String FIELD_PATH = "path";
    /** エントリの {@code type} フィールド（{@code "fixed"}／{@code "variable"}）と、フィールド定義の {@code type}（フィールドの型）のキー */
    public static final String FIELD_TYPE = "type";
    /** エントリの {@code directives} フィールドのキー */
    public static final String FIELD_DIRECTIVES = "directives";
    /** エントリの {@code records} フィールドのキー */
    public static final String FIELD_RECORDS = "records";
    /** レコードの {@code record_type} フィールドのキー */
    public static final String FIELD_RECORD_TYPE = "record_type";
    /** レコードの {@code fields} フィールドのキー */
    public static final String FIELD_FIELDS = "fields";
    /** フィールド定義の {@code name} のキー */
    public static final String FIELD_NAME = "name";
    /** フィールド定義の {@code length} のキー */
    public static final String FIELD_LENGTH = "length";

    // ========================================================================
    // ファイル種別定数
    // ========================================================================

    /** 固定長ファイルを表す {@code type} の値 */
    public static final String FILE_TYPE_FIXED = "fixed";

    // ========================================================================
    // メッセージ系定数
    // ========================================================================

    /** {@code messages} のエントリの {@code fw_header} フィールド（FW 制御ヘッダ）のキー */
    public static final String FIELD_FW_HEADER = "fw_header";

    /** {@code record_type} を省略したレコードと、{@code messages} のレコードのレコードタイプ名 */
    public static final String DEFAULT_RECORD_TYPE = "default";

    // ========================================================================
    // 値の検査
    // ========================================================================

    /** 値に書けないバックスラッシュと {@code r} の 2 文字（Java 文字列としては {@code "\\r"}） */
    private static final String LITERAL_CR = "\\r";

    // ========================================================================
    // ユーティリティメソッド
    // ========================================================================

    /** インスタンスを作らない。 */
    private YamlSection() {
    }

    /**
     * YAML の Map から、指定したキーの値をリストとして取得する。
     * 値がリストでない場合（キーが無い場合、値が null の場合を含む）は空リストを返す。
     *
     * @param map YAML の Map
     * @param key キー
     * @return 値のリスト
     */
    @SuppressWarnings("unchecked")
    public static List<Object> getList(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val instanceof List) {
            return (List<Object>) val;
        }
        return Collections.emptyList();
    }

    /**
     * 値を {@code Map<String, Object>} にキャストする。Map でない場合は空の Map を返す。
     *
     * @param obj 値（null 可）
     * @return Map
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> castMap(Object obj) {
        if (obj instanceof Map) {
            return (Map<String, Object>) obj;
        }
        return Collections.emptyMap();
    }

    /**
     * 設定値（パス・ファイルの種類・フィールド名など）を文字列に変換する。
     * テストデータの値の変換には {@link #objectToString(Object)} を使うこと。
     *
     * @param value 設定値（null 可）
     * @return 文字列。{@code value} が null の場合は null
     */
    public static String toStr(Object value) {
        return value != null ? value.toString() : null;
    }

    /**
     * テストデータの値を文字列に変換する。設定値の変換には {@link #toStr(Object)} を使うこと。
     * <p>
     * {@link #toStr(Object)} と分けているのは、テストデータの値の変換規則だけを変えられるようにするためである。
     * </p>
     *
     * @param value テストデータの値（null 可）
     * @return 文字列。{@code value} が null の場合は null
     */
    public static String objectToString(Object value) {
        return toStr(value);
    }

    /**
     * データ行のうち、行として存在しないもの（値を 1 つも持たない行）を取り除く。
     *
     * <p>
     * 空のマッピング（{@code {}}）と、マッピングでない行を取り除く。空文字 {@code ""} と null は値として扱うため、
     * すべての値が {@code ""} や null の行は残る。
     * </p>
     *
     * <p>
     * テーブル系セクションと {@code list_maps} の行（マッピングのリスト）に使う。
     * 値の配列を行とするファイル系・メッセージ系の {@code rows} に使うと、すべての行が取り除かれる。
     * 値をインタープリタに通す（{@link #interpret(String, List, String)}）より前に使うこと（本体の Excel 形式と同じ順序）。
     * </p>
     *
     * @param rows データ行のリスト
     * @return 行として存在しないものを取り除いたリスト
     */
    public static List<Object> dropBlankRows(List<Object> rows) {
        List<Object> result = new ArrayList<Object>(rows.size());
        for (Object row : rows) {
            if (!isBlankRow(row)) {
                result.add(row);
            }
        }
        return result;
    }

    /**
     * 行として存在しないもの（値を 1 つも持たない行。マッピングでない行を含む）か判定する。
     *
     * @param row 行
     * @return 行として存在しない場合 {@code true}
     */
    private static boolean isBlankRow(Object row) {
        return castMap(row).isEmpty();
    }

    /**
     * 値を持つ最初の行のキーを、カラム名（マーカーカラムを含む。YAML の記述順。大文字小文字はそのまま）として決める。
     * 値を 1 つも持たない行は飛ばす（{@link #dropBlankRows(List)} と同じ判定）。
     *
     * @param rows データ行のリスト
     * @return カラム名のリスト。値を持つ行が 1 つも無い場合は空リスト
     */
    public static List<String> resolveColumns(List<Object> rows) {
        for (Object row : rows) {
            if (!isBlankRow(row)) {
                return new ArrayList<String>(castMap(row).keySet());
            }
        }
        return new ArrayList<String>();
    }

    /**
     * マーカーカラム（{@code [COL]} の形のカラム名）か判定する。
     *
     * @param column カラム名（null 可）
     * @return マーカーカラムの場合 {@code true}。{@code column} が null の場合は {@code false}
     */
    public static boolean isMarker(String column) {
        return column != null && column.startsWith("[") && column.endsWith("]");
    }

    /**
     * 値をインタープリタに通して変換する。
     *
     * <p>
     * 変換の前に、値がバックスラッシュと {@code r} の 2 文字を含まないことを確かめる。
     * Excel 形式の標準の設定ではこの 2 文字は CR に変換されるため、2 文字のままの値は存在しないからである。
     * インタープリタが null や空の場合も、この確かめは行う（値は変換せずに返す）。
     * ただし、同期応答メッセージ送信の 4 セクションは、この確かめを行わない（{@link #rejectLiteralCr} を参照）。
     * </p>
     *
     * @param value   変換する値（null 可。null の場合は確かめも変換もせず null を返す）
     * @param interps インタープリタ（null・空可）
     * @param source  例外メッセージに出す出所（{@link #entrySource(String, String, String)} で組み立てたもの）
     * @return 変換後の値
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    public static String interpret(String value, List<TestDataInterpreter> interps, String source) {
        if (value == null) {
            return null;
        }
        rejectLiteralCr(value, source);
        if (interps == null || interps.isEmpty()) {
            return value;
        }
        InterpretationContext ctx = new InterpretationContext(value, interps);
        return ctx.invokeNext();
    }

    /**
     * 例外メッセージに出す出所（{@code "<セクションキー> entry <フィールド名>='<値>'"} の形の文字列）を組み立てる。
     * 書式をこのメソッドの 1 か所で決めるため、出所はこのメソッドで組み立てること。
     *
     * @param sectionKey セクションキー（例: {@link #KEY_SETUP_TABLES}）
     * @param field      エントリを特定するフィールド名（{@link #FIELD_TABLE}／{@link #FIELD_PATH}／{@link #FIELD_ID}）
     * @param value      そのフィールドの値（null 可。{@code null} の場合はそのまま {@code 'null'} と出る）
     * @return {@code "setup_tables entry table='USER'"} 形式の文字列
     */
    public static String entrySource(String sectionKey, String field, String value) {
        return sectionKey + " entry " + field + "='" + value + "'";
    }

    /**
     * 値がバックスラッシュと {@code r} の 2 文字を含む場合に、例外を投げる。
     *
     * <p>
     * Excel 形式の標準の設定では、この 2 文字はインタープリタ（{@code LineSeparatorInterpreter}）で CR に変換されるため、
     * 2 文字のままの値は存在しない。YAML 形式は改行を YAML の構文で書くため、{@code interpreters} に {@code LineSeparatorInterpreter} を指定しない。
     * そのため、CR として扱わずにエラーにする。
     * </p>
     *
     * <p>
     * 同期応答メッセージ送信の 4 セクション（{@link #isSendSyncMessageSectionKey}）は、この検査を行わない。
     * 本体（テスティングフレームワークの Excel 形式の処理）は、この電文を、プロジェクトが登録する
     * {@code messagingTestDataParser} で読む。このパーサに {@code LineSeparatorInterpreter} を設定していない
     * プロジェクトでは、Excel 形式でも 2 文字のまま読まれるため、2 文字のままの値が存在する。YAML 形式は
     * それを 2 文字のまま読む。セクションは、{@code source} の先頭のセクションキーの完全一致で判定する
     * （{@link #entrySource(String, String, String)} の書式）。
     * </p>
     *
     * <p>
     * 値の判定は部分一致である。大文字の {@code R} は対象外とする（Excel 形式でも CR に変換されないため）。
     * </p>
     *
     * @param value  確かめる値（null 可。null の場合は何もしない）
     * @param source 例外メッセージに出す出所（{@link #entrySource(String, String, String)} で組み立てたもの）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    static void rejectLiteralCr(String value, String source) {
        if (value == null || !value.contains(LITERAL_CR) || isSendSyncSource(source)) {
            return;
        }
        throw new IllegalStateException(
                "A value containing a backslash followed by 'r' cannot be written in YAML format. "
                        + "In Excel format this 2-character sequence is converted to CR, "
                        + "so such a value does not exist in the testing framework "
                        + "(except in the send-sync message sections, where it is kept as is). "
                        + "To write an actual CR, write it in the YAML source as \"\\r\" "
                        + "(one backslash inside double quotes), not as \"\\\\r\" (two backslashes). "
                        + "value=[" + value + "], source=" + source);
    }

    /**
     * {@link BinaryFileInterpreter} を先頭に積んだ、新しいインタープリタのリストを返す。引数のリストは変更しない。
     *
     * @param path         テストデータの取得元パス（{@link BinaryFileInterpreter} が使う）
     * @param interpreters インタープリタ（null 可。null の場合は空として扱う）
     * @return 新しいインタープリタのリスト
     */
    public static List<TestDataInterpreter> addBinaryFileInterpreter(String path,
                                                               List<TestDataInterpreter> interpreters) {
        BinaryFileInterpreter fileInterpreter = new BinaryFileInterpreter(path);
        List<TestDataInterpreter> result = new ArrayList<TestDataInterpreter>(
                (interpreters != null ? interpreters.size() : 0) + 1);
        result.add(fileInterpreter);
        if (interpreters != null) {
            result.addAll(interpreters);
        }
        return result;
    }

    /**
     * 整形済みのグループ ID（{@code "[xxx]"} または {@code ""}）と、YAML に書いたグループ ID が一致するか判定する。
     *
     * @param rawGroupId        YAML エントリの {@code group_id} 値（null の場合はグループなし）
     * @param requestedFormatted 呼び出し側が保持する整形済みグループ ID（{@code "[xxx]"} または {@code ""}）
     * @return 一致する場合 {@code true}
     */
    public static boolean groupMatches(String rawGroupId, String requestedFormatted) {
        String formatted = rawGroupId != null ? "[" + rawGroupId + "]" : "";
        return formatted.equals(requestedFormatted);
    }

    /**
     * 出所が、同期応答メッセージ送信の 4 セクションのエントリのものか判定する。
     *
     * @param source {@link #entrySource(String, String, String)} で組み立てた出所
     * @return 同期応答メッセージ送信の 4 セクションのエントリの場合 {@code true}
     */
    private static boolean isSendSyncSource(String source) {
        if (source == null) {
            return false;
        }
        int end = source.indexOf(" entry ");
        return end > 0 && isSendSyncMessageSectionKey(source.substring(0, end));
    }

    /**
     * 指定されたセクションキーが、同期応答メッセージ送信で使う 4 セクション
     * （{@code expected_request_header_messages}／{@code expected_request_body_messages}／
     * {@code response_header_messages}／{@code response_body_messages}）のいずれかか判定する。
     *
     * @param sectionKey セクションキー
     * @return 同期応答メッセージ送信の 4 セクションのいずれかの場合 {@code true}
     */
    public static boolean isSendSyncMessageSectionKey(String sectionKey) {
        return KEY_EXPECTED_REQUEST_HEADER_MESSAGES.equals(sectionKey)
                || KEY_EXPECTED_REQUEST_BODY_MESSAGES.equals(sectionKey)
                || KEY_RESPONSE_HEADER_MESSAGES.equals(sectionKey)
                || KEY_RESPONSE_BODY_MESSAGES.equals(sectionKey);
    }

    /**
     * メッセージ系のデータタイプ（{@code MESSAGE} と、同期応答メッセージ送信の 4 種）を、YAML のセクションキーに変換する。
     *
     * @param dataType データタイプ
     * @return セクションキー
     * @throws IllegalArgumentException メッセージ系以外のデータタイプの場合
     */
    public static String dataTypeToSectionKey(DataType dataType) {
        switch (dataType) {
            case MESSAGE:                          return KEY_MESSAGES;
            case EXPECTED_REQUEST_HEADER_MESSAGES: return KEY_EXPECTED_REQUEST_HEADER_MESSAGES;
            case EXPECTED_REQUEST_BODY_MESSAGES:   return KEY_EXPECTED_REQUEST_BODY_MESSAGES;
            case RESPONSE_HEADER_MESSAGES:         return KEY_RESPONSE_HEADER_MESSAGES;
            case RESPONSE_BODY_MESSAGES:           return KEY_RESPONSE_BODY_MESSAGES;
            default:
                throw new IllegalArgumentException("Unsupported DataType for messaging: " + dataType);
        }
    }
}
