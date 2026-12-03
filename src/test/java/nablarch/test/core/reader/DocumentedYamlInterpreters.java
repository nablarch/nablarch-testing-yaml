package nablarch.test.core.reader;

import nablarch.core.repository.SystemRepository;
import nablarch.test.core.util.interpreter.TestDataInterpreter;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 解説書が YAML 形式のテストデータに指定するインタープリタを、システムリポジトリから取得する。
 *
 * <p>
 * インタープリタは、デフォルト設定 {@code nablarch/test/test-data.xml} に定義されているものを使う。
 * 取得する前に、{@code unit-test.xml} でシステムリポジトリを初期化しておくこと。
 * </p>
 */
public final class DocumentedYamlInterpreters {

    /** インスタンス化しない。 */
    private DocumentedYamlInterpreters() {
    }

    /**
     * テストデータ（{@code testDataParser}）に指定するインタープリタを取得する。
     *
     * @return {@code dateTimeInterpreter}、{@code compositeInterpreter} の順のリスト
     */
    public static List<TestDataInterpreter> forTestData() {
        return Arrays.asList(
                SystemRepository.<TestDataInterpreter>get("dateTimeInterpreter"),
                SystemRepository.<TestDataInterpreter>get("compositeInterpreter"));
    }

    /**
     * HTTPメッセージ送信の応答電文のテストデータ（{@code messagingTestDataParser}）に指定するインタープリタを取得する。
     *
     * @return {@code compositeInterpreter} だけのリスト
     */
    public static List<TestDataInterpreter> forMessaging() {
        return Collections.singletonList(SystemRepository.<TestDataInterpreter>get("compositeInterpreter"));
    }
}
