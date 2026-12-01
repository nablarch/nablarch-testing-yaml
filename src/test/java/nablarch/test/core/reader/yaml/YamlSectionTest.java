package nablarch.test.core.reader.yaml;

import nablarch.test.core.reader.DataType;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link YamlSection} の静的ユーティリティメソッドに対する単体テスト。
 *
 * <p>
 * DB 不要 — @RunWith なし。純粋なロジック検証のみ。
 * </p>
 */
public class YamlSectionTest {

    // ========================================================================
    // castMap: 非 Map を渡した場合は空 Map が返ること
    // ========================================================================

    /**
     * [YamlSection] castMap: String を渡した場合は空 Map が返ること。
     *
     * <p>
     * Given: castMap に String "hello" を渡す（Map ではない）<br>
     * When:  castMap("hello") を呼ぶ<br>
     * Then:  空 Map が返ること
     * </p>
     */
    @Test
    public void castMap_nonMapReturnsEmptyMap() {
        // When
        java.util.Map<String, Object> result = YamlSection.castMap("hello");

        // Then
        assertTrue("非 Map を渡した場合は空 Map が返ること", result.isEmpty());
    }

    /**
     * [YamlSection] castMap: Integer を渡した場合は空 Map が返ること。
     *
     * <p>
     * Given: castMap に Integer 42 を渡す（Map ではない）<br>
     * When:  castMap(42) を呼ぶ<br>
     * Then:  空 Map が返ること
     * </p>
     */
    @Test
    public void castMap_integerReturnsEmptyMap() {
        // When
        java.util.Map<String, Object> result = YamlSection.castMap(42);

        // Then
        assertTrue("Integer を渡した場合は空 Map が返ること", result.isEmpty());
    }

    // ========================================================================
    // dataTypeToSectionKey: MESSAGE → "messages"
    // ========================================================================

    /**
     * [YamlSection] dataTypeToSectionKey: DataType.MESSAGE → "messages" が返ること。
     *
     * <p>
     * Given: DataType.MESSAGE<br>
     * When:  YamlSection.dataTypeToSectionKey(DataType.MESSAGE) を呼ぶ<br>
     * Then:  "messages" が返ること
     * </p>
     */
    @Test
    public void dataTypeToSectionKey_messageMapsToMessages() {
        // When
        String key = YamlSection.dataTypeToSectionKey(DataType.MESSAGE);

        // Then
        assertThat("DataType.MESSAGE は 'messages' キーにマップされること", key, is("messages"));
    }

    // ========================================================================
    // isSendSyncMessageSectionKey: 送信同期4セクションだけが true になること
    // ========================================================================

    /**
     * [YamlSection] isSendSyncMessageSectionKey: 同期応答メッセージ送信で使う 4 セクションのみ
     * {@code true} が返ること。
     *
     * <p>
     * この 4 セクションでは {@code record_type} の記載値がそのままレコード種別になり、
     * {@code messages} では記載値が使われず "default" になる。その振り分けの判定を固定する<br>
     * Given: 送信同期 4 セクションのキー・{@code messages}・ファイル系セクションキー・null<br>
     * When:  YamlSection.isSendSyncMessageSectionKey を呼ぶ<br>
     * Then:  送信同期 4 セクションのみ true、それ以外は false が返ること
     * </p>
     */
    @Test
    public void isSendSyncMessageSectionKey_onlySendSyncFourSectionsAreTrue() {
        // When / Then: 送信同期4セクション
        assertThat("expected_request_header_messages は送信同期セクションであること",
                YamlSection.isSendSyncMessageSectionKey("expected_request_header_messages"), is(true));
        assertThat("expected_request_body_messages は送信同期セクションであること",
                YamlSection.isSendSyncMessageSectionKey("expected_request_body_messages"), is(true));
        assertThat("response_header_messages は送信同期セクションであること",
                YamlSection.isSendSyncMessageSectionKey("response_header_messages"), is(true));
        assertThat("response_body_messages は送信同期セクションであること",
                YamlSection.isSendSyncMessageSectionKey("response_body_messages"), is(true));

        // When / Then: それ以外
        assertThat("messages は送信同期セクションではないこと",
                YamlSection.isSendSyncMessageSectionKey("messages"), is(false));
        assertThat("setup_files は送信同期セクションではないこと",
                YamlSection.isSendSyncMessageSectionKey("setup_files"), is(false));
        assertThat("expected_files は送信同期セクションではないこと",
                YamlSection.isSendSyncMessageSectionKey("expected_files"), is(false));
        assertThat("null は送信同期セクションではないこと",
                YamlSection.isSendSyncMessageSectionKey(null), is(false));
    }

    // ========================================================================
    // toStr: 非 null 値の toString が返ること
    // ========================================================================

    /**
     * [YamlSection] toStr: 非 null 値を渡した場合はその toString が返ること。
     *
     * <p>
     * Given: 非 null の String "hello"<br>
     * When:  YamlSection.toStr("hello") を呼ぶ<br>
     * Then:  "hello" が返ること
     * </p>
     */
    @Test
    public void toStr_nonNullReturnsToString() {
        // When
        String result = YamlSection.toStr("hello");

        // Then
        assertThat("非 null 値の toString が返ること", result, is("hello"));
    }

    /**
     * [YamlSection] toStr: Integer を渡した場合はその文字列表現が返ること。
     *
     * <p>
     * Given: Integer 42<br>
     * When:  YamlSection.toStr(42) を呼ぶ<br>
     * Then:  "42" が返ること
     * </p>
     */
    @Test
    public void toStr_integerReturnsStringRepresentation() {
        // When
        String result = YamlSection.toStr(42);

        // Then
        assertThat("Integer の toStr は '42' を返すこと", result, is("42"));
    }

    /**
     * [YamlSection] toStr: null を渡した場合は null が返ること。
     *
     * <p>
     * Given: null<br>
     * When:  YamlSection.toStr(null) を呼ぶ<br>
     * Then:  null が返ること
     * </p>
     */
    @Test
    public void toStr_nullReturnsNull() {
        // When
        String result = YamlSection.toStr(null);

        // Then
        assertThat("null を渡した場合は null が返ること", result, nullValue());
    }

    // ========================================================================
    // interpret: interps が null/空のとき value がそのまま返ること
    // ========================================================================

    /**
     * [YamlSection] interpret: interpreters リストが null の場合は value がそのまま返ること。
     *
     * <p>
     * Given: value="test", interps=null<br>
     * When:  YamlSection.interpret("test", null, source) を呼ぶ<br>
     * Then:  "test" がそのまま返ること
     * </p>
     */
    @Test
    public void interpret_nullInterpretersReturnsValueAsIs() {
        // When
        String result = YamlSection.interpret("test", null, "list_maps entry id='dummy'");

        // Then
        assertThat("interpreters が null のとき value がそのまま返ること", result, is("test"));
    }

    /**
     * [YamlSection] interpret: interpreters リストが空の場合は value がそのまま返ること。
     *
     * <p>
     * Given: value="hello", interps=空リスト<br>
     * When:  YamlSection.interpret("hello", emptyList, source) を呼ぶ<br>
     * Then:  "hello" がそのまま返ること
     * </p>
     */
    @Test
    public void interpret_emptyInterpretersReturnsValueAsIs() {
        // Given
        List<nablarch.test.core.util.interpreter.TestDataInterpreter> emptyList = Collections.emptyList();

        // When
        String result = YamlSection.interpret("hello", emptyList, "list_maps entry id='dummy'");

        // Then
        assertThat("interpreters が空のとき value がそのまま返ること", result, is("hello"));
    }

    /**
     * [YamlSection] interpret: value が null の場合は null が返ること。
     *
     * <p>
     * Given: value=null, interps=何らかのリスト<br>
     * When:  YamlSection.interpret(null, emptyList, source) を呼ぶ<br>
     * Then:  null が返ること
     * </p>
     */
    @Test
    public void interpret_nullValueReturnsNull() {
        // When
        String result = YamlSection.interpret(
                null, Collections.<nablarch.test.core.util.interpreter.TestDataInterpreter>emptyList(),
                "list_maps entry id='dummy'");

        // Then
        assertThat("value が null のとき null が返ること", result, nullValue());
    }

    // ========================================================================
    // interpret: インタープリタが 1 つも渡されなくても検査は行われること
    // ========================================================================

    /**
     * [YamlSection] interpret: interpreters リストが空でもバックスラッシュと r の 2 文字は拒否されること。
     *
     * <p>
     * 何を担保するか: {@code interpret} が検査（{@code rejectLiteralCr}）を、インタープリタチェーンが
     * 空かどうかを見る早期 return より<b>前</b>に呼ぶこと。空チェーンは実在する経路であり、
     * {@link InterpreterResolver#raw()} は常に空チェーンを返す。これを使うのが下流の変換ツール
     * {@code nablarch-testing-converter} の {@code YamlBuilderAccessor}
     * （{@code InterpreterResolver.raw()} を使う）である。順序が入れ替わると、変換ツールの YAML 読み取りだけが
     * 黙ってこの 2 文字を受け入れてしまう<br>
     * Given: value に 2 文字（{@code "\\r"}）、interps に空リスト<br>
     * When:  {@code YamlSection.interpret(value, emptyList, source)} を呼ぶ<br>
     * Then:  IllegalStateException がスローされ、メッセージに値と出所が含まれること
     * </p>
     */
    @Test
    public void interpret_emptyInterpretersStillRejectsLiteralCr() {
        // Given
        List<nablarch.test.core.util.interpreter.TestDataInterpreter> emptyList = Collections.emptyList();

        // When
        try {
            YamlSection.interpret("\\r", emptyList, "list_maps entry id='dummy'");
            fail("IllegalStateException が期待される");
        } catch (IllegalStateException e) {
            // Then
            assertThat("値がメッセージに含まれること", e.getMessage(), containsString("value=[\\r]"));
            assertThat("出所がメッセージに含まれること", e.getMessage(),
                    containsString("source=list_maps entry id='dummy'"));
        }
    }

    /**
     * [YamlSection] interpret: interpreters リストが null でもバックスラッシュと r の 2 文字は
     * 拒否されること。
     *
     * <p>
     * 何を担保するか: 空チェーンと同じく、null チェーンでも検査が早期 return より前に行われること。
     * 空と null は {@code interpret} の同じ条件式（{@code interps == null || interps.isEmpty()}）で
     * 早期 return するが、片方だけ通るテストにしないため両方を固定する<br>
     * Given: value に 2 文字（{@code "\\r"}）、interps に null<br>
     * When:  {@code YamlSection.interpret(value, null, source)} を呼ぶ<br>
     * Then:  IllegalStateException がスローされ、メッセージに値と出所が含まれること
     * </p>
     */
    @Test
    public void interpret_nullInterpretersStillRejectsLiteralCr() {
        // When
        try {
            YamlSection.interpret("\\r", null, "list_maps entry id='dummy'");
            fail("IllegalStateException が期待される");
        } catch (IllegalStateException e) {
            // Then
            assertThat("値がメッセージに含まれること", e.getMessage(), containsString("value=[\\r]"));
            assertThat("出所がメッセージに含まれること", e.getMessage(),
                    containsString("source=list_maps entry id='dummy'"));
        }
    }

    /**
     * [YamlSection] interpret: 同期応答メッセージ送信の 4 セクションでは、バックスラッシュと r の 2 文字を拒否せず、
     * そのまま返すこと。
     *
     * <p>
     * 何を担保するか: 4 セクションのキーそれぞれで、検査を外すこと。判定は {@code source} の先頭のセクションキーで行う<br>
     * Given: 4 セクションのキーで組み立てた出所と、2 文字（{@code "a\\rb"}）を含む値<br>
     * When:  {@code YamlSection.interpret(value, null, source)} を呼ぶ<br>
     * Then:  例外にならず、値が 2 文字のまま返ること
     * </p>
     */
    @Test
    public void interpret_literalCrIsKeptInSendSyncSections() {
        for (String key : new String[] {
                YamlSection.KEY_EXPECTED_REQUEST_HEADER_MESSAGES, YamlSection.KEY_EXPECTED_REQUEST_BODY_MESSAGES,
                YamlSection.KEY_RESPONSE_HEADER_MESSAGES, YamlSection.KEY_RESPONSE_BODY_MESSAGES}) {
            String source = YamlSection.entrySource(key, YamlSection.FIELD_ID, "x");
            assertThat(key, YamlSection.interpret("a\\rb", null, source), is("a\\rb"));
        }
    }

    /**
     * [YamlSection] interpret: 同期応答メッセージ送信の 4 セクション以外は、バックスラッシュと r の 2 文字を
     * 拒否すること。
     *
     * <p>
     * 何を担保するか: 検査を外すのは 4 セクションだけで、{@code MESSAGE} 用の {@code messages}、表、ファイル、
     * {@code list_maps}、4 セクションに似た名前（前方一致）は、拒否のままであること<br>
     * Given: 4 セクション以外のキー（4 セクションのキーに文字を足したものを含む）で組み立てた出所<br>
     * When:  {@code YamlSection.interpret("\\r", null, source)} を呼ぶ<br>
     * Then:  いずれも IllegalStateException がスローされること
     * </p>
     */
    @Test
    public void interpret_literalCrIsRejectedOutsideSendSyncSections() {
        for (String key : new String[] {
                YamlSection.KEY_MESSAGES, YamlSection.KEY_SETUP_TABLES, YamlSection.KEY_EXPECTED_TABLES,
                YamlSection.KEY_LIST_MAPS, YamlSection.KEY_SETUP_FILES, YamlSection.KEY_EXPECTED_FILES,
                YamlSection.KEY_RESPONSE_BODY_MESSAGES + "_x"}) {
            String source = YamlSection.entrySource(key, YamlSection.FIELD_ID, "x");
            try {
                YamlSection.interpret("\\r", null, source);
                fail(key + ": IllegalStateException が期待される");
            } catch (IllegalStateException e) {
                assertThat(key, e.getMessage(), containsString("source=" + source));
            }
        }
    }

    /**
     * [YamlSection] interpret: 出所が null のときは、セクションを判定できないため、拒否すること。
     *
     * <p>
     * Given: 出所が null、値に 2 文字（{@code "\\r"}）<br>
     * When:  {@code YamlSection.interpret(value, null, null)} を呼ぶ<br>
     * Then:  IllegalStateException がスローされること
     * </p>
     */
    @Test
    public void interpret_nullSourceRejectsLiteralCr() {
        try {
            YamlSection.interpret("\\r", null, null);
            fail("IllegalStateException が期待される");
        } catch (IllegalStateException e) {
            assertThat(e.getMessage(), containsString("source=null"));
        }
    }

    // ========================================================================
    // entrySource: 出所文字列の書式
    // ========================================================================

    /**
     * [YamlSection] entrySource: 出所文字列が {@code "<セクション> entry <フィールド>='<値>'"} 形式になること。
     *
     * <p>
     * 何を担保するか: 6 箇所の生成側を集めたヘルパが、{@code rejectLiteralCr} の {@code @param source} が
     * 定める書式どおりに組み立てること。ビルダ側の各テストはこの書式を逐語で assert している<br>
     * Given: セクションキー・フィールド名・値<br>
     * When:  {@code YamlSection.entrySource(...)} を呼ぶ<br>
     * Then:  {@code "setup_tables entry table='USER'"} 等になること
     * </p>
     */
    @Test
    public void entrySource_formatsSectionFieldAndValue() {
        assertThat("table 形式", YamlSection.entrySource(
                YamlSection.KEY_SETUP_TABLES, YamlSection.FIELD_TABLE, "USER"),
                is("setup_tables entry table='USER'"));
        assertThat("id 形式", YamlSection.entrySource(
                YamlSection.KEY_LIST_MAPS, YamlSection.FIELD_ID, "row1"),
                is("list_maps entry id='row1'"));
        assertThat("path 形式", YamlSection.entrySource(
                YamlSection.KEY_EXPECTED_FILES, YamlSection.FIELD_PATH, "dir/a.csv"),
                is("expected_files entry path='dir/a.csv'"));
    }

    // ========================================================================
    // addBinaryFileInterpreter: interpreters が null の場合も BinaryFileInterpreter のみのリストが返ること
    // ========================================================================

    // ========================================================================
    // isMarker: null column は false を返すこと
    // ========================================================================

    /**
     * [YamlSection] isMarker: null を渡した場合は false が返ること。
     *
     * <p>
     * Given: column=null<br>
     * When:  YamlSection.isMarker(null) を呼ぶ<br>
     * Then:  false が返ること
     * </p>
     */
    @Test
    public void isMarker_nullReturnsFalse() {
        // When
        boolean result = YamlSection.isMarker(null);

        // Then
        assertThat("null を渡した場合は false が返ること", result, is(false));
    }

    /**
     * [YamlSection] addBinaryFileInterpreter: interpreters が null の場合、
     * BinaryFileInterpreter のみを含む 1 件のリストが返ること。
     *
     * <p>
     * Given: interpreters=null<br>
     * When:  YamlSection.addBinaryFileInterpreter("somePath", null) を呼ぶ<br>
     * Then:  サイズ 1 のリストが返り、先頭要素が BinaryFileInterpreter であること
     * </p>
     */
    @Test
    public void addBinaryFileInterpreter_nullInterpretersReturnsSingletonList() {
        // When
        List<nablarch.test.core.util.interpreter.TestDataInterpreter> result =
                YamlSection.addBinaryFileInterpreter("src/test/java/", null);

        // Then
        assertThat("interpreters が null でも BinaryFileInterpreter を 1 件含むリストが返ること",
                result.size(), is(1));
        assertTrue("先頭要素が BinaryFileInterpreter であること",
                result.get(0) instanceof nablarch.test.core.util.interpreter.BinaryFileInterpreter);
    }
    // ========================================================================
    // resolveColumns: 先頭のキーを持つ行のキーをカラム名として決定すること
    // ========================================================================

    /**
     * 値を指定して記述順を保つ行（{@link LinkedHashMap}）を組み立てる。
     * SnakeYAML のマッピングロード結果に合わせる。
     *
     * @param keyValues キーと値を交互に並べたもの
     */
    private static Map<String, Object> rowOf(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    /**
     * 全ての値を {@code "v"} とした行を {@link #rowOf(Object...)} で組み立てる。
     * 値そのものが問われないテスト（列名解決等）で使う。
     * 空マッピング（{@code {}}）の行は本メソッドではなく {@link #rowOf(Object...)} を引数なしで
     * 呼んで組み立てる（戻り値は同じだが、キーを持たない行はキーを列挙しない方の呼び方に揃える、
     * という本テストクラス内の表記規約）。
     */
    private static Map<String, Object> rowWithKeys(String... keys) {
        Object[] keyValues = new Object[keys.length * 2];
        for (int i = 0; i < keys.length; i++) {
            keyValues[i * 2] = keys[i];
            keyValues[i * 2 + 1] = "v";
        }
        return rowOf(keyValues);
    }

    /**
     * [YamlSection] resolveColumns: 先頭が空マッピングでも、後続で最初にキーを持つ行のキーが記述順で返ること。
     *
     * <p>
     * Given: 空マッピング行・3 キーの行・2 キーの行 からなる rows<br>
     * When:  YamlSection.resolveColumns(rows) を呼ぶ<br>
     * Then:  2 番目の行の 3 キーが YAML 記述順で返ること（後続行のキーは影響しないこと）
     * </p>
     */
    @Test
    public void resolveColumns_returnsKeysOfFirstKeyedRowInDeclarationOrder() {
        // Given
        List<Object> rows = Arrays.<Object>asList(
                rowOf(),
                rowWithKeys("COL_C", "COL_A", "COL_B"),
                rowWithKeys("COL_A"));

        // When
        List<String> result = YamlSection.resolveColumns(rows);

        // Then
        assertThat("先頭のキーを持つ行のキーが記述順で返ること",
                result, is(Arrays.asList("COL_C", "COL_A", "COL_B")));
    }

    /**
     * [YamlSection] resolveColumns: rows が空の場合は空リストが返ること。
     *
     * <p>
     * Given: 空の rows<br>
     * When:  YamlSection.resolveColumns(emptyList) を呼ぶ<br>
     * Then:  空リストが返ること
     * </p>
     */
    @Test
    public void resolveColumns_emptyRowsReturnsEmptyList() {
        // When
        List<String> result = YamlSection.resolveColumns(Collections.emptyList());

        // Then
        assertTrue("rows が空の場合は空リストが返ること", result.isEmpty());
    }

    /**
     * [YamlSection] resolveColumns: 全行が空マッピングの場合は空リストが返ること。
     *
     * <p>
     * Given: 空マッピング行のみ 2 件からなる rows<br>
     * When:  YamlSection.resolveColumns(rows) を呼ぶ<br>
     * Then:  空リストが返ること
     * </p>
     */
    @Test
    public void resolveColumns_allEmptyMappingRowsReturnsEmptyList() {
        // Given
        List<Object> rows = Arrays.<Object>asList(rowOf(), rowOf());

        // When
        List<String> result = YamlSection.resolveColumns(rows);

        // Then
        assertTrue("キーを持つ行が 1 つも無い場合は空リストが返ること", result.isEmpty());
    }

    /**
     * [YamlSection] resolveColumns: 全行がマッピングでない値（スカラ）の場合は空リストが返ること。
     *
     * <p>
     * Given: String と Integer だけからなる rows<br>
     * When:  YamlSection.resolveColumns(rows) を呼ぶ<br>
     * Then:  空リストが返ること
     * </p>
     */
    @Test
    public void resolveColumns_allScalarRowsReturnsEmptyList() {
        // Given
        List<Object> rows = Arrays.<Object>asList("scalar", 42);

        // When
        List<String> result = YamlSection.resolveColumns(rows);

        // Then
        assertTrue("キーを持つ行が 1 つも無い場合は空リストが返ること", result.isEmpty());
    }

    /**
     * [YamlSection] resolveColumns: マッピングでない行（スカラ等）を読み飛ばして後続の行から列名を決めること。
     *
     * <p>
     * YAML ファイル経由ではスキーマ（{@code rows.items} が {@code {"type":"object"}}）が
     * スカラ行を弾くため、この経路はこの単体テストでしか担保できない。<br>
     * Given: String 行・Integer 行・2 キーの行 からなる rows<br>
     * When:  YamlSection.resolveColumns(rows) を呼ぶ<br>
     * Then:  スカラ行が読み飛ばされ、3 番目の行の 2 キーが返ること
     * </p>
     */
    @Test
    public void resolveColumns_skipsNonMappingRows() {
        // Given
        List<Object> rows = Arrays.<Object>asList("scalar", 42, rowWithKeys("COL_X", "COL_Y"));

        // When
        List<String> result = YamlSection.resolveColumns(rows);

        // Then
        assertThat("マッピングでない行を読み飛ばして後続の行から列名を決めること",
                result, is(Arrays.asList("COL_X", "COL_Y")));
    }

    /**
     * [YamlSection] resolveColumns: カラム名の大文字小文字がそのまま保持されること。
     *
     * <p>
     * Given: 大文字小文字が混在するキーを持つ行 1 件からなる rows<br>
     * When:  YamlSection.resolveColumns(rows) を呼ぶ<br>
     * Then:  キーが大文字小文字を変換されずに返ること
     * </p>
     */
    @Test
    public void resolveColumns_preservesColumnNameCase() {
        // Given
        List<Object> rows = Arrays.<Object>asList(rowWithKeys("pkCol1", "PK_COL2", "Varchar2Col"));

        // When
        List<String> result = YamlSection.resolveColumns(rows);

        // Then
        assertThat("大文字小文字が保持されること",
                result, is(Arrays.asList("pkCol1", "PK_COL2", "Varchar2Col")));
    }

    // ========================================================================
    // dropBlankRows: 行として存在しないもの（値を 1 つも持たない行）だけを取り除くこと
    // ========================================================================

    /**
     * [YamlSection] dropBlankRows: 空マッピング行だけが取り除かれ、全ての値が空文字の行は残ること。
     *
     * <p>
     * 何を担保するか: 読み飛ばされるのは値を 1 つも持たない行だけであり、YAML 形式ではその条件は
     * {@code rows:} の要素が空マッピング {@code {}} であること。{@code ""} と書いた空文字は値であるため、
     * すべての値が {@code ""} の行は読み飛ばされず、全カラムが空文字の行として読み込まれる<br>
     * 本体（Excel 経路）でも同じである。{@code PoiXlsReader#isBlankLine} は生セル
     * （{@code Cell#toString()}）を {@code String#isEmpty()} だけで判定するため、Excel で {@code ""} と
     * 書いたセルは 2 文字の文字列として非空になり、その行は読み飛ばされない（セルから引用符を外す
     * {@code QuotationTrimmer} は空行判定より後の値加工である）。<br>
     * Given: 空マッピング行・全ての値が空文字の行・値を持つ行 からなる rows<br>
     * When:  YamlSection.dropBlankRows(rows) を呼ぶ<br>
     * Then:  空マッピング行だけが取り除かれ、残る 2 件が記述順で返ること
     * </p>
     */
    @Test
    public void dropBlankRows_removesOnlyEmptyMappingRow() {
        // Given
        List<Object> rows = Arrays.<Object>asList(
                rowOf(),
                rowOf("COL_A", "", "COL_B", ""),
                rowOf("COL_A", "v", "COL_B", ""));

        // When
        List<Object> result = YamlSection.dropBlankRows(rows);

        // Then
        assertThat("空マッピング行だけが取り除かれること", result.size(), is(2));
        assertThat("1 件目が全ての値が空文字の行であること",
                result.get(0), is((Object) rowOf("COL_A", "", "COL_B", "")));
        assertThat("2 件目が値を持つ行であること", result.get(1), is((Object) rowOf("COL_A", "v", "COL_B", "")));
    }

    /**
     * [YamlSection] dropBlankRows: マーカーカラムだけが値を持つ行も残ること。
     *
     * <p>
     * 何を担保するか: 空行の判定はマーカーカラムを除外する前に行われるため、マーカーカラムだけに
     * 値がある行も読み飛ばされないこと<br>
     * Given: "[NO]" のみ値を持ち他は空文字の行 1 件からなる rows<br>
     * When:  YamlSection.dropBlankRows(rows) を呼ぶ<br>
     * Then:  その行が残ること
     * </p>
     */
    @Test
    public void dropBlankRows_keepsRowHavingOnlyMarkerColumnValue() {
        // Given
        List<Object> rows = Arrays.<Object>asList(rowOf("[NO]", "1", "COL_A", ""));

        // When
        List<Object> result = YamlSection.dropBlankRows(rows);

        // Then
        assertThat("マーカーカラムを除外する前に判定するため行が残ること", result.size(), is(1));
    }

    /**
     * [YamlSection] dropBlankRows: マッピングでない行（スカラ等）が取り除かれること。
     *
     * <p>
     * Given: String 行・Integer 行・値を持つ行 からなる rows<br>
     * When:  YamlSection.dropBlankRows(rows) を呼ぶ<br>
     * Then:  値を持つ行 1 件のみが返ること
     * </p>
     */
    @Test
    public void dropBlankRows_removesNonMappingRows() {
        // Given
        List<Object> rows = Arrays.<Object>asList("scalar", 42, rowOf("COL_A", "v"));

        // When
        List<Object> result = YamlSection.dropBlankRows(rows);

        // Then
        assertThat("マッピングでない行が取り除かれること", result.size(), is(1));
        assertThat(result.get(0), is((Object) rowOf("COL_A", "v")));
    }

    /**
     * [YamlSection] dropBlankRows: 値が全て Java null の行は残ること。
     *
     * <p>
     * スキップ条件は値を 1 つも持たない行（空マッピング {@code {}}）だけであり、Java null は値であるため
     * 行として残る。YAML ではクォートなしの {@code null} とキーだけ書いた {@code COL:} がロード時点で
     * Java null になるため、どちらの書き方の行もここで残る。<br>
     * Given: 全ての値が Java null の行 1 件からなる rows<br>
     * When:  YamlSection.dropBlankRows(rows) を呼ぶ<br>
     * Then:  その行が残ること
     * </p>
     */
    @Test
    public void dropBlankRows_keepsRowHavingOnlyNullValues() {
        // Given
        List<Object> rows = Arrays.<Object>asList(rowOf("COL_A", null, "COL_B", null));

        // When
        List<Object> result = YamlSection.dropBlankRows(rows);

        // Then
        assertThat("値が全て Java null でもキーを持つ行であるため残ること", result.size(), is(1));
        assertThat("残った行が全ての値が null の行であること",
                result.get(0), is((Object) rowOf("COL_A", null, "COL_B", null)));
    }
}
