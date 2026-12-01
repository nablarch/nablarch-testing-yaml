package nablarch.test.core.reader.yaml;

import nablarch.test.NablarchTestUtils;
import nablarch.test.core.file.DataFile;
import nablarch.test.core.file.DataFileFragment;
import nablarch.test.core.file.FixedLengthFile;
import nablarch.test.core.file.VariableLengthFile;
import nablarch.test.core.util.interpreter.TestDataInterpreter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static nablarch.test.core.reader.yaml.YamlSection.DEFAULT_RECORD_TYPE;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_DIRECTIVES;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_FIELDS;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_GROUP_ID;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_LENGTH;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_NAME;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_PATH;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_RECORDS;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_RECORD_TYPE;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_ROWS;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_TYPE;
import static nablarch.test.core.reader.yaml.YamlSection.FILE_TYPE_FIXED;
import static nablarch.test.core.reader.yaml.YamlSection.castMap;
import static nablarch.test.core.reader.yaml.YamlSection.getList;
import static nablarch.test.core.reader.yaml.YamlSection.groupMatches;
import static nablarch.test.core.reader.yaml.YamlSection.interpret;
import static nablarch.test.core.reader.yaml.YamlSection.objectToString;
import static nablarch.test.core.reader.yaml.YamlSection.toStr;

/**
 * YAML のファイル系セクション（{@code setup_files}／{@code expected_files}）から、本体のオブジェクト
 * （{@link DataFile}）を直接組み立てるビルダ。
 *
 * @author kiyotis
 */
public final class YamlFileBuilder {

    /** 取得元パスごとにインタープリタを決めるもの */
    private final InterpreterResolver interpreterResolver;

    /**
     * コンストラクタ。
     *
     * @param interpreterResolver 取得元パスごとにインタープリタを決めるもの
     */
    public YamlFileBuilder(InterpreterResolver interpreterResolver) {
        this.interpreterResolver = interpreterResolver;
    }

    /**
     * ファイル系セクションから指定グループの {@link DataFile} 群を組み立てる。
     *
     * @param yaml       YAML トップレベル Map
     * @param sectionKey セクションキー（例: {@code "setup_files"}）
     * @param groupId    整形済みグループ ID
     * @param basePath   取得元パス
     * @return DataFile リスト
     * @throws IllegalStateException エントリに {@code path} が無い場合、
     *                               値がバックスラッシュと {@code r} の 2 文字を含む場合
     */
    public List<DataFile> buildDataFileList(Map<String, Object> yaml, String sectionKey,
                                            String groupId, String basePath) {
        List<DataFile> result = new ArrayList<DataFile>();
        List<TestDataInterpreter> interps = interpreterResolver.resolve(basePath);
        for (Object entry : getList(yaml, sectionKey)) {
            Map<String, Object> map = castMap(entry);
            if (!groupMatches(toStr(map.get(FIELD_GROUP_ID)), groupId)) {
                continue;
            }
            String path = toStr(map.get(FIELD_PATH));
            if (path == null) {
                throw new IllegalStateException(
                        "Missing required field 'path' in " + sectionKey + " entry. groupId=" + groupId
                                + ", basePath=" + basePath);
            }
            DataFile file = FILE_TYPE_FIXED.equals(toStr(map.get(FIELD_TYPE)))
                    ? new FixedLengthFile(path)
                    : new VariableLengthFile(path);
            String source = YamlSection.entrySource(sectionKey, FIELD_PATH, path);
            applyDirectives(file, mapDirectives(map), interps, source);
            buildFragmentsForFile(file, getList(map, FIELD_RECORDS), interps, source);
            result.add(file);
        }
        return result;
    }

    /**
     * エントリの {@code directives:} を、インタープリタに通さずに写し取る（YAML の記述順を保つ）。
     *
     * @param entry エントリ
     * @return ディレクティブの Map。{@code directives:} が無い場合は空の Map
     */
    static Map<String, String> mapDirectives(Map<String, Object> entry) {
        Map<String, String> directives = new LinkedHashMap<String, String>();
        Object directivesObj = entry.get(FIELD_DIRECTIVES);
        if (directivesObj == null) {
            return directives;
        }
        for (Map.Entry<String, Object> e : castMap(directivesObj).entrySet()) {
            directives.put(e.getKey(), toStr(e.getValue()));
        }
        return directives;
    }

    /**
     * 通常ファイル用（{@code setup_files}／{@code expected_files}）にレコード群から
     * {@link DataFileFragment} を組み立てる。
     *
     * <p>{@code record_type} は記述された値をそのまま使用する（未指定の場合のみ {@code "default"}）。</p>
     *
     * @param file    ファイル
     * @param records 生のレコードレイアウト Map 群（YAML 順）
     * @param interps インタープリタ
     * @param source  値の検査に失敗したときに例外メッセージへ出す出所
     *                （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合
     */
    static void buildFragmentsForFile(DataFile file, List<Object> records,
                                      List<TestDataInterpreter> interps, String source) {
        buildFragmentsInternal(file, records, false, true, false, interps, source);
    }

    /**
     * メッセージ（値行に連番を付けないもの）用に、レコード群から {@link DataFileFragment} を組み立てる。
     *
     * <p>長さを省略したフィールドは {@code "-"}（動的計算）とする。値行に連番は付けない。</p>
     *
     * @param file           ファイル
     * @param records        生のレコードレイアウト Map 群（YAML 順）
     * @param keepRecordType {@code record_type} の記載値をレコード種別として保持するか
     *                       （{@code false} の場合は記載値によらず {@code "default"}）
     * @param interps        インタープリタ
     * @param source         値の検査に失敗したときに例外メッセージへ出す出所
     *                       （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    static void buildFragmentsForMessage(DataFile file, List<Object> records, boolean keepRecordType,
                                         List<TestDataInterpreter> interps, String source) {
        buildFragmentsInternal(file, records, true, keepRecordType, false, interps, source);
    }

    /**
     * 同期応答メッセージ送信のメッセージ用に、レコード群から {@link DataFileFragment} を組み立てる。
     *
     * <p>長さを省略したフィールドは {@code "-"}（動的計算）とする。
     * 本体の同期応答メッセージ送信のメッセージ（Excel 形式では値行の先頭のセルが連番）と同じ形にするため、
     * 各値行に 1 始まりの連番を {@link DataFileFragment#FIRST_FIELD_NO} として付ける。</p>
     *
     * @param file           ファイル
     * @param records        生のレコードレイアウト Map 群（YAML 順）
     * @param keepRecordType {@code record_type} の記載値をレコード種別として保持するか
     *                       （{@code false} の場合は記載値によらず {@code "default"}）
     * @param interps        インタープリタ
     * @param source         値の検査に失敗したときに例外メッセージへ出す出所
     *                       （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    static void buildFragmentsForSendSync(DataFile file, List<Object> records, boolean keepRecordType,
                                          List<TestDataInterpreter> interps, String source) {
        buildFragmentsInternal(file, records, true, keepRecordType, true, interps, source);
    }

    /**
     * レコード群から {@link DataFileFragment} を組み立てる共通実装。
     *
     * @param file           ファイル
     * @param records        生のレコードレイアウト Map 群（YAML 順）
     * @param messaging      true の場合メッセージ系経路として、長さ未指定フィールドを
     *                       {@code "-"}（動的計算）として扱う
     * @param keepRecordType true の場合 {@code record_type} の記載値をレコード種別として保持する
     *                       （未指定の場合のみ {@code "default"}）。false の場合は記載値によらず
     *                       {@code "default"} になる。
     * @param withId         true の場合、各値行に連番（1 始まりの行インデックス）を
     *                       {@link DataFileFragment#FIRST_FIELD_NO} として付与する。
     *                       {@code messaging} が true のときだけ指定すること。
     * @param interps        インタープリタ
     * @param source         値の検査に失敗したときに例外メッセージへ出す出所
     *                       （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    private static void buildFragmentsInternal(DataFile file, List<Object> records,
                                               boolean messaging, boolean keepRecordType, boolean withId,
                                               List<TestDataInterpreter> interps, String source) {
        for (Object recordObj : records) {
            Map<String, Object> record = castMap(recordObj);
            String recordType = toStr(record.get(FIELD_RECORD_TYPE));

            DataFileFragment fragment = file.getNewFragment();
            fragment.setRecordType(keepRecordType && recordType != null
                    ? recordType
                    : DEFAULT_RECORD_TYPE);

            List<Object> fields = getList(record, FIELD_FIELDS);
            List<String> names = new ArrayList<String>(fields.size());
            List<String> types = new ArrayList<String>(fields.size());
            List<String> lengths = new ArrayList<String>(fields.size());
            boolean hasLength = false;
            for (Object fieldObj : fields) {
                Map<String, Object> field = castMap(fieldObj);
                names.add(toStr(field.get(FIELD_NAME)));
                types.add(toStr(field.get(FIELD_TYPE)));
                String length = toStr(field.get(FIELD_LENGTH));
                if (length != null) {
                    hasLength = true;
                    lengths.add(length);
                } else {
                    lengths.add(null);
                }
            }

            fragment.setNames(names);
            fragment.setTypes(types);

            // メッセージは常に固定長のため、長さを設定する。
            // それ以外は length フィールドが 1 件以上ある場合だけ設定する。
            if (messaging || hasLength) {
                List<String> cleanedLengths = new ArrayList<String>(lengths.size());
                for (String l : lengths) {
                    cleanedLengths.add(l != null ? l : (messaging ? "-" : ""));
                }
                fragment.setLengths(cleanedLengths);
            }

            int rowNo = 1;
            for (Object rowObj : getList(record, FIELD_ROWS)) {
                // スキーマの検証で rows の要素は配列に限られるが、直後の無検査のキャストを守るため残す
                if (!(rowObj instanceof List)) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                List<Object> rowList = (List<Object>) rowObj;
                List<String> rowValues = new ArrayList<String>(rowList.size());
                for (Object cell : rowList) {
                    rowValues.add(interpret(objectToString(cell), interps, source));
                }
                // 本体と同じ規則にするため、インタープリタに通した後で、本体と同じ方法で末尾の空要素を取り除く
                List<String> trimmedValues = NablarchTestUtils.trimTailCopy(rowValues);
                if (withId) {
                    fragment.addValueWithId(trimmedValues, String.valueOf(rowNo));
                } else {
                    fragment.addValue(trimmedValues);
                }
                rowNo++;
            }
        }
    }

    /**
     * ディレクティブ Map を {@link DataFile} に適用する。
     *
     * @param file       ファイル
     * @param directives ディレクティブ Map（YAML 記述順）
     * @param interps    インタープリタ
     * @param source     値の検査に失敗したときに例外メッセージへ出す出所
     *                   （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    static void applyDirectives(DataFile file, Map<String, String> directives,
                                List<TestDataInterpreter> interps, String source) {
        for (Map.Entry<String, String> e : directives.entrySet()) {
            file.setDirective(e.getKey(), interpret(e.getValue(), interps, source));
        }
    }

}
