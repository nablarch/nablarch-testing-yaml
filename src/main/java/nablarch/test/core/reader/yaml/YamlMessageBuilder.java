package nablarch.test.core.reader.yaml;

import nablarch.core.repository.SystemRepository;
import nablarch.core.util.StringUtil;
import nablarch.test.NablarchTestUtils;
import nablarch.test.core.file.FixedLengthFile;
import nablarch.test.core.file.MockMessages;
import nablarch.test.core.messaging.MessagePool;
import nablarch.test.core.messaging.RequestTestingMessagePool;
import nablarch.test.core.util.interpreter.TestDataInterpreter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static nablarch.test.core.reader.yaml.YamlSection.FIELD_FW_HEADER;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_GROUP_ID;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_ID;
import static nablarch.test.core.reader.yaml.YamlSection.FIELD_RECORDS;
import static nablarch.test.core.reader.yaml.YamlSection.castMap;
import static nablarch.test.core.reader.yaml.YamlSection.getList;
import static nablarch.test.core.reader.yaml.YamlSection.objectToString;
import static nablarch.test.core.reader.yaml.YamlSection.groupMatches;
import static nablarch.test.core.reader.yaml.YamlSection.toStr;

/**
 * YAML のメッセージ系セクション（{@code messages}／{@code expected_request_*_messages}／
 * {@code response_*_messages}）から、本体のオブジェクト（{@link MessagePool}）を直接組み立てるビルダ。
 *
 * <p>
 * FW 制御ヘッダ（{@code fw_header:}）の検証と、値をインタープリタに通す処理は、実際に読み出すメッセージに
 * ついてだけ行う。同じファイルの別のエントリの誤りで、読み出しが失敗しないようにするためである
 * （スキーマに違反する誤りは、ファイルを読み込む時点でエラーになる）。
 * </p>
 *
 * <p>
 * 許可するキー（{@code reader.fwHeaderfields} の名前）以外のキーを例外にする点は、本体と意図的に異なる。
 * 本体の {@code MessageParser} は、許可するキー以外の名前の行を、エラーにせず本文のフィールド名の行として扱う。
 * これに対し YAML 形式では、{@code fw_header:} は本文（{@code records:}）と分かれた専用の項目であり、
 * 許可するキー以外のキーが別の意味を持つことは無いため、例外とする。
 * </p>
 *
 * @author kiyotis
 */
public final class YamlMessageBuilder {

    /** FW 制御ヘッダの項目名を設定する {@link SystemRepository} のキー（本体 {@code MessageParser} と同じ） */
    private static final String FW_HEADER_KEY = "reader.fwHeaderfields";

    /**
     * {@code reader.fwHeaderfields} 省略時の FW 制御ヘッダの項目名（本体 {@code MessageParser} と同じ）。
     */
    private static final Set<String> DEFAULT_FW_HEADER_FIELDS = Collections.unmodifiableSet(
            NablarchTestUtils.asSet("requestId", "userId", "resendFlag", "resultCode"));

    /** 取得元パスごとにインタープリタを決めるもの */
    private final InterpreterResolver interpreterResolver;

    /**
     * コンストラクタ。
     *
     * @param interpreterResolver 取得元パスごとにインタープリタを決めるもの
     */
    public YamlMessageBuilder(InterpreterResolver interpreterResolver) {
        this.interpreterResolver = interpreterResolver;
    }

    /**
     * メッセージ系セクションから指定 ID の {@link MessagePool} を組み立てる。
     *
     * @param yaml        YAML トップレベル Map
     * @param sectionKey  セクションキー（例: {@code "messages"}）
     * @param id          メッセージ ID
     * @param useFwHeader {@code true} の場合、{@code fw_header:} を FW 制御ヘッダとして読む。
     *                    {@code false} の場合、FW 制御ヘッダは空の Map
     * @param basePath    取得元パス
     * @return {@link MessagePool}（実体は {@link RequestTestingMessagePool}）、または存在しない場合 null
     * @throws IllegalStateException {@code fw_header:} がマップでない場合、許可されていないキーがある場合、
     *                               値やキーがバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    public MessagePool buildMessagePool(Map<String, Object> yaml, String sectionKey, String id,
                                        boolean useFwHeader, String basePath) {
        MessageContent content = buildMessageContent(yaml, sectionKey, id, useFwHeader, basePath);
        return content == null ? null : new RequestTestingMessagePool(content.getBody(), content.getFwHeader());
    }

    /**
     * メッセージ系セクションから指定 ID の本文（固定長ファイル）と FW 制御ヘッダを組み立てる。
     *
     * <p>
     * {@link #buildMessagePool} が {@link RequestTestingMessagePool} へ包む前の構成要素を返す。
     * 本体の {@link MessagePool} は本文を返す public なメソッドを持たないため、本文の {@link FixedLengthFile} が必要な場合は、このメソッドを使う。
     * </p>
     *
     * @param yaml        YAML トップレベル Map
     * @param sectionKey  セクションキー（例: {@code "messages"}）
     * @param id          メッセージ ID
     * @param useFwHeader {@code true} の場合、{@code fw_header:} を FW 制御ヘッダとして読む。
     *                    {@code false} の場合、FW 制御ヘッダは空の Map
     * @param basePath    取得元パス
     * @return 本文と FW 制御ヘッダ、または存在しない場合 null
     * @throws IllegalStateException {@code fw_header:} がマップでない場合、許可されていないキーがある場合、
     *                               値やキーがバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    public MessageContent buildMessageContent(Map<String, Object> yaml, String sectionKey, String id,
                                              boolean useFwHeader, String basePath) {
        List<TestDataInterpreter> interps = interpreterResolver.resolve(basePath);
        for (Object entry : getList(yaml, sectionKey)) {
            Map<String, Object> map = castMap(entry);
            if (id.equals(toStr(map.get(FIELD_ID)))) {
                String source = YamlSection.entrySource(sectionKey, FIELD_ID, id);
                boolean sendSync = YamlSection.isSendSyncMessageSectionKey(sectionKey);
                // 同期応答メッセージ送信の電文は、本体の SendSyncMessageParser と同じく MockMessages で組み立てる。
                // MockMessages は、障害系テストの値（errorMode:timeout など）をパディング除去の対象外にする。
                FixedLengthFile file = buildMessageBodyFile(
                        sendSync ? new MockMessages(id) : new FixedLengthFile(id), map, sendSync,
                        interps, source);
                Map<String, String> fwHeader = useFwHeader
                        ? convertFwHeader(map.get(FIELD_FW_HEADER), interps, source)
                        : Collections.<String, String>emptyMap();
                return new MessageContent(fwHeader, file);
            }
        }
        return null;
    }

    /**
     * メッセージ系セクションから、指定したグループの同期応答メッセージ送信のメッセージのリストを組み立てる。
     *
     * @param yaml       YAML トップレベル Map
     * @param sectionKey セクションキー
     * @param groupId    グループ ID（整形済み形式 {@code "[xxx]"} または {@code ""}）
     * @param basePath   取得元パス
     * @return {@link RequestTestingMessagePool} リスト。該当するメッセージが 1 件も無い場合は null
     *         （本体の Excel 形式と同じ）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    public List<RequestTestingMessagePool> buildSendSyncList(Map<String, Object> yaml, String sectionKey,
                                                             String groupId, String basePath) {
        List<TestDataInterpreter> interps = interpreterResolver.resolve(basePath);
        List<RequestTestingMessagePool> result = new ArrayList<RequestTestingMessagePool>();
        for (Object entry : getList(yaml, sectionKey)) {
            Map<String, Object> map = castMap(entry);
            if (!groupMatches(toStr(map.get(FIELD_GROUP_ID)), groupId)) {
                continue;
            }
            String id = toStr(map.get(FIELD_ID));
            MockMessages file = buildSendSyncFile(
                    id, map, YamlSection.isSendSyncMessageSectionKey(sectionKey), interps,
                    YamlSection.entrySource(sectionKey, FIELD_ID, id));
            RequestTestingMessagePool pool =
                    new RequestTestingMessagePool(file, Collections.<String, String>emptyMap());
            if (id != null) {
                pool.setRequestId(id);
            }
            result.add(pool);
        }
        return result.isEmpty() ? null : result;
    }

    /**
     * メッセージ系セクションから、指定したグループの同期応答メッセージ送信の本文（固定長ファイル）のリストを組み立てる。
     * 変換ツール（nablarch-testing-converter）が使う。
     *
     * <p>
     * {@link #buildSendSyncList} が {@link RequestTestingMessagePool} へ包む前の本文を返す。
     * 各 {@link MockMessages} の {@link nablarch.test.core.file.DataFile#getPath() path} は
     * エントリの {@code id}（無指定は空文字）に一致する。
     * グループ ID は、角括弧の無い値のまま照合する
     * （{@link #buildSendSyncList} は角括弧付きの整形済み ID で照合する）。
     * </p>
     *
     * @param yaml       YAML トップレベル Map
     * @param sectionKey セクションキー
     * @param groupId    グループ ID（角括弧の無い値）
     * @param basePath   取得元パス
     * @return 本文（固定長ファイル）リスト（記述順。対象が無ければ空）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    public List<FixedLengthFile> buildSendSyncBodies(Map<String, Object> yaml, String sectionKey,
                                                     String groupId, String basePath) {
        List<TestDataInterpreter> interps = interpreterResolver.resolve(basePath);
        List<FixedLengthFile> result = new ArrayList<FixedLengthFile>();
        for (Object entry : getList(yaml, sectionKey)) {
            Map<String, Object> map = castMap(entry);
            String rawGroupId = toStr(map.get(FIELD_GROUP_ID));
            if (rawGroupId != null && rawGroupId.equals(groupId)) {
                String id = toStr(map.get(FIELD_ID));
                result.add(buildSendSyncFile(id, map,
                        YamlSection.isSendSyncMessageSectionKey(sectionKey), interps,
                        YamlSection.entrySource(sectionKey, FIELD_ID, id)));
            }
        }
        return result;
    }

    /**
     * 同期応答メッセージ送信の本文（{@link MockMessages}）を 1 エントリ分組み立てる。
     *
     * @param id             エントリの id（{@code null} 可。{@code null} の場合 path は空文字）
     * @param map            エントリ Map
     * @param keepRecordType {@code record_type} の記載値をレコード種別として保持するか
     * @param interps        インタープリタ
     * @param source         値の検査に失敗したときに例外メッセージへ出す出所
     *                       （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @return 本文
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    private static MockMessages buildSendSyncFile(String id, Map<String, Object> map, boolean keepRecordType,
                                                  List<TestDataInterpreter> interps, String source) {
        MockMessages file = new MockMessages(id != null ? id : "");
        return buildSendSyncBodyFile(file, map, keepRecordType, interps, source);
    }

    /**
     * メッセージ（値行に連番を付けないもの）用の本文ファイルに、ディレクティブとレコードレイアウト
     * （{@code records} 全件）を組み立てて返す。
     *
     * @param file           本文ファイル（{@link FixedLengthFile}）
     * @param map            エントリ Map
     * @param keepRecordType {@code record_type} の記載値をレコード種別として保持するか
     * @param interps        インタープリタ
     * @param source         値の検査に失敗したときに例外メッセージへ出す出所
     *                       （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @param <T>            本文ファイルの具体型
     * @return 組み立て済みの本文ファイル（引数と同一インスタンス）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    private static <T extends FixedLengthFile> T buildMessageBodyFile(T file, Map<String, Object> map,
                                                                       boolean keepRecordType,
                                                                       List<TestDataInterpreter> interps,
                                                                       String source) {
        YamlFileBuilder.applyDirectives(file, YamlFileBuilder.mapDirectives(map), interps, source);
        YamlFileBuilder.buildFragmentsForMessage(file, getList(map, FIELD_RECORDS), keepRecordType,
                interps, source);
        return file;
    }

    /**
     * 同期応答メッセージ送信の本文ファイルに、ディレクティブとレコードレイアウト（{@code records} 全件）を組み立てて返す。
     *
     * <p>値行に連番（FIRST_FIELD_NO）を付与する。</p>
     *
     * @param file           本文ファイル（{@link MockMessages}）
     * @param map            エントリ Map
     * @param keepRecordType {@code record_type} の記載値をレコード種別として保持するか
     * @param interps        インタープリタ
     * @param source         値の検査に失敗したときに例外メッセージへ出す出所
     *                       （{@link YamlSection#rejectLiteralCr(String, String)} の {@code source} 引数）
     * @param <T>            本文ファイルの具体型
     * @return 組み立て済みの本文ファイル（引数と同一インスタンス）
     * @throws IllegalStateException 値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    private static <T extends FixedLengthFile> T buildSendSyncBodyFile(T file, Map<String, Object> map,
                                                                        boolean keepRecordType,
                                                                        List<TestDataInterpreter> interps,
                                                                        String source) {
        YamlFileBuilder.applyDirectives(file, YamlFileBuilder.mapDirectives(map), interps, source);
        YamlFileBuilder.buildFragmentsForSendSync(file, getList(map, FIELD_RECORDS), keepRecordType,
                interps, source);
        return file;
    }

    /**
     * 生の {@code fw_header} 値を検証し、{@code Map<String,String>} へ変換する。
     *
     * <p>
     * 値はインタープリタに通す。Excel 形式（本体の {@code MessageParser}）も FW 制御ヘッダの値を
     * インタープリタに通すため、特殊記法（{@code ${半角数字,10}} など）を同じく使える。
     * キーはディレクティブのキーと同じくインタープリタに通さず、{@code reader.fwHeaderfields} の名前と
     * 完全一致で照合する。Excel 形式はキーのセルもインタープリタに通すが、既定のキーの名前（{@code requestId} など）は
     * 特殊記法を含まないため、結果は同じになる（{@code reader.fwHeaderfields} に特殊記法を含む名前を設定することは
     * 想定しない）。インタープリタで変わるキー（名前の前後にクォートの文字を含むものなど）を書いた場合は、
     * 許可されないキーとして例外になり、黙って結果が変わることはない。
     * </p>
     *
     * <p>
     * キーにも、バックスラッシュと {@code r} の 2 文字が含まれないことを確かめる。{@code fw_header:} のキーは、
     * スキーマが任意のキーを許し、許可するキーの名前も {@code reader.fwHeaderfields} で変えられるため、
     * ほかでは止められないからである。
     * </p>
     *
     * @param fwHeaderObj 生の fw_header 値（マップ／その他／null）
     * @param interps     値に適用するインタープリタ
     * @param source      出所（例外メッセージ用。{@code "messages entry id='req001'"} の形）
     * @return FW 制御ヘッダ Map（省略時・null 時は空 Map）
     * @throws IllegalStateException {@code fw_header} がマップでない場合、許可されていないキーがある場合、
     *                               キーや値がバックスラッシュと {@code r} の 2 文字を含む場合（同期応答メッセージ送信の 4 セクションを除く）
     */
    private Map<String, String> convertFwHeader(Object fwHeaderObj, List<TestDataInterpreter> interps,
                                                String source) {
        if (fwHeaderObj == null) {
            return Collections.emptyMap();
        }
        if (!(fwHeaderObj instanceof Map)) {
            throw new IllegalStateException(
                    "fw_header in " + source + " must be a map, "
                            + "but was: " + fwHeaderObj.getClass().getSimpleName());
        }
        Set<String> allowedFields = fwHeaderFields();
        Map<String, String> fwHeader = new LinkedHashMap<String, String>();
        for (Map.Entry<?, ?> kv : ((Map<?, ?>) fwHeaderObj).entrySet()) {
            String key = objectToString(kv.getKey());
            // 許可するキーの判定より前に確かめる（後にすると、この 2 文字を含む名前を許可した設定では
            // 確かめずに通り抜けるため）
            YamlSection.rejectLiteralCr(key, source);
            if (!allowedFields.contains(key)) {
                throw new IllegalStateException(
                        "fw_header in " + source + " has unknown key '" + key + "'. "
                                + "allowed keys (" + FW_HEADER_KEY + "): " + formatAllowedFields(allowedFields));
            }
            fwHeader.put(key, YamlSection.interpret(objectToString(kv.getValue()), interps, source));
        }
        return fwHeader;
    }

    /**
     * 例外メッセージ用に、許可される FW 制御ヘッダの項目名を辞書順・クォート付きで整形する。
     *
     * <p>
     * {@code reader.fwHeaderfields} は前後の空白を取り除かずに分割するため、名前の前後の空白が見分けられるよう、
     * 各名前を {@code '} で囲む。メッセージが毎回同じになるよう、辞書順にする。
     * </p>
     *
     * @param allowedFields 許可される項目名の集合
     * @return {@code ['a', 'b']} 形式の文字列
     */
    private static String formatAllowedFields(Set<String> allowedFields) {
        StringBuilder sb = new StringBuilder("[");
        for (String field : new TreeSet<String>(allowedFields)) {
            if (sb.length() > 1) {
                sb.append(", ");
            }
            sb.append('\'').append(field).append('\'');
        }
        return sb.append(']').toString();
    }

    /**
     * {@code fw_header:} に記載できる FW 制御ヘッダの項目名を取得する。
     *
     * <p>
     * {@code reader.fwHeaderfields} が設定されていればその名前（カンマ区切り。前後の空白は取り除かない）、
     * 設定されていなければ既定の 4 つ（{@code requestId}・{@code userId}・{@code resendFlag}・{@code resultCode}）を
     * 返す。本体 {@code MessageParser} と同じキー・同じ既定値・同じ分割（{@link NablarchTestUtils#makeArray}）である。
     * </p>
     * <p>
     * 本クラスはパーサが保持し続けるため、設定の変更を取りこぼさないよう、呼び出しのたびに設定から取得する。
     * </p>
     *
     * @return FW 制御ヘッダの項目名の集合（変更できない）
     */
    private static Set<String> fwHeaderFields() {
        String configured = SystemRepository.getString(FW_HEADER_KEY);
        return StringUtil.isNullOrEmpty(configured)
                ? DEFAULT_FW_HEADER_FIELDS
                : Collections.unmodifiableSet(
                        NablarchTestUtils.asSet(NablarchTestUtils.makeArray(configured)));
    }
}
