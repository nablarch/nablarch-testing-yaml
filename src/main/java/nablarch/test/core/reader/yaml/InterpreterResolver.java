package nablarch.test.core.reader.yaml;

import java.util.Collections;
import java.util.List;

import nablarch.test.core.util.interpreter.BinaryFileInterpreter;
import nablarch.test.core.util.interpreter.TestDataInterpreter;

/**
 * ビルダが値をインタープリタに通すときに使うインタープリタを、取得元パス（basePath）ごとに決める。
 *
 * <p>
 * {@link BinaryFileInterpreter} は取得元パスに依存する（{@code ${binaryFile:相対パス}} を basePath
 * 起点で解決する）ため、ビルダを作るときには決められず、読み込みごとに決める必要がある。
 * </p>
 *
 * @author kiyobot
 */
public interface InterpreterResolver {

    /**
     * 指定した取得元パスに対するインタープリタを返す。
     *
     * @param basePath 取得元パス（{@code ${binaryFile:...}} の相対解決起点）
     * @return インタープリタ
     */
    List<TestDataInterpreter> resolve(String basePath);

    /**
     * 取得元パスごとに、設定したインタープリタの先頭へ {@link BinaryFileInterpreter} を積むリゾルバを返す。
     *
     * @param base 設定したインタープリタ（{@code null} 可。{@code null} の場合は空として扱う）
     * @return 取得元パスごとに {@link BinaryFileInterpreter} を先頭へ積むリゾルバ
     */
    static InterpreterResolver withBinaryFile(List<TestDataInterpreter> base) {
        return basePath -> YamlSection.addBinaryFileInterpreter(basePath, base);
    }

    /**
     * インタープリタを 1 つも積まず、値を記法のまま扱うリゾルバを返す。
     * 変換ツール（nablarch-testing-converter）が使う。
     *
     * @return 常に空のチェーンを返すリゾルバ
     */
    static InterpreterResolver raw() {
        return basePath -> Collections.<TestDataInterpreter>emptyList();
    }
}
