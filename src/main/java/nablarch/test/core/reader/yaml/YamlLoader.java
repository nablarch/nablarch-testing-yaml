package nablarch.test.core.reader.yaml;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import nablarch.test.NablarchTestUtils;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * YAML 形式のテストデータのファイルを読み込み、スキーマで検証する。
 * 読み込んだ結果をキャッシュする読み方（{@link #load}）と、キャッシュしない読み方（{@link #loadWithoutCache}）がある。
 *
 * <p>
 * YAML 1.2 として読む（{@code no}・{@code yes}・{@code on}・{@code off} は文字列になる）。重複キーはエラーにする。
 * </p>
 *
 * @author kiyotis
 */
public final class YamlLoader {

    /** YAML ファイルの拡張子 */
    private static final String YAML_EXTENSION = ".yaml";

    /** スキーマのクラスパス上の位置 */
    private static final String SCHEMA_RESOURCE_PATH = "nablarch/test/ntf-testdata-yaml-schema.json";

    /** キャッシュする YAML ファイルの最大数（本体の {@link nablarch.test.core.reader.TableDataParser} などのキャッシュと同じ） */
    private static final int YAML_CACHE_MAX_SIZE = 8;

    /** YAML キャッシュ（filePath → 解析済み Map）。アクセス順 LRU で最大 {@value #YAML_CACHE_MAX_SIZE} エントリを保持する。 */
    private static final Map<String, Map<String, Object>> YAML_CACHE =
            NablarchTestUtils.createLRUMap(YAML_CACHE_MAX_SIZE);

    /** スキーマで検証するために、読み込んだ YAML を JSON に変換する */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /** スキーマ */
    private static final JsonSchema JSON_SCHEMA;

    // スキーマは本モジュールの jar に同梱するリソースであり、通常の実行環境ではクラスパスから欠落しない。
    // schemaStream == null と IOException の分岐は、クラスローダを細工しない限り到達不能な防御である。
    static {
        try (InputStream schemaStream = YamlLoader.class.getClassLoader()
                .getResourceAsStream(SCHEMA_RESOURCE_PATH)) {
            if (schemaStream == null) {
                throw new IllegalStateException("Schema file not found on classpath: " + SCHEMA_RESOURCE_PATH);
            }
            // スキーマ違反のメッセージは、実行する JVM のロケールによらず英語にする
            // （ライブラリは既定で JVM のロケールのメッセージを使う。日本語のロケールでは日本語になる）
            // builder() は、既定のコンストラクタと既定値が異なる（エラーのパスの書式など）ため、コンストラクタで作る
            SchemaValidatorsConfig config = new SchemaValidatorsConfig();
            config.setLocale(Locale.ENGLISH);
            JSON_SCHEMA = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
                    .getSchema(schemaStream, config);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load JSON schema from: " + SCHEMA_RESOURCE_PATH, e);
        }
    }

    /** インスタンスを作らない。 */
    private YamlLoader() {
    }

    /**
     * basePath と resourceName から、YAML ファイルのパス（拡張子を含む）を組み立てる。
     *
     * @param basePath     取得元パス
     * @param resourceName リソース名（拡張子なし）
     * @return ファイルパス文字列
     */
    private static String buildFilePath(String basePath, String resourceName) {
        return join(basePath, resourceName) + YAML_EXTENSION;
    }

    /**
     * データコンテナ（テストデータをまとめるディレクトリ）のパスを組み立てる。
     *
     * <p>
     * データコンテナの名前は resourceName の最後の {@code "/"} より前の部分とする。
     * resourceName に {@code "/"} が含まれない場合は resourceName 全体を名前とする。
     * </p>
     *
     * @param basePath     取得元パス
     * @param resourceName リソース名（拡張子なし）
     * @return データコンテナのディレクトリのパス
     */
    private static String buildContainerPath(String basePath, String resourceName) {
        int index = resourceName.lastIndexOf('/');
        String containerName = (index < 0) ? resourceName : resourceName.substring(0, index);
        return join(basePath, containerName);
    }

    /**
     * basePath と名前を "/" 1 つで連結する。
     * basePath が末尾 "/" 付きの場合は余分な "/" を追加しない。
     *
     * @param basePath 取得元パス
     * @param name     連結する名前
     * @return 連結したパス文字列
     */
    private static String join(String basePath, String name) {
        if (basePath.endsWith("/")) {
            return basePath + name;
        }
        return basePath + "/" + name;
    }

    /**
     * テストデータ YAML の読み込み設定を組み立てる。
     *
     * <p>
     * 重複キーを禁止し、ドキュメントのサイズ上限を設けない。
     * テストデータはプロジェクトが自分で書くローカルの信頼できる入力であるため、
     * パーサ既定のサイズ上限（3,145,728 code points）を掛ける理由が無い。
     * </p>
     *
     * @return YAML 読み込み設定
     */
    public static LoadSettings loadSettings() {
        return LoadSettings.builder()
                .setAllowDuplicateKeys(false)
                .setCodePointLimit(Integer.MAX_VALUE)
                .build();
    }

    /**
     * 指定した YAML ファイルを読み込み、トップレベルの Map を返す。
     * 同じファイルのパスで読み込み済みの場合は、キャッシュから返す。
     *
     * @param basePath     取得元パス
     * @param resourceName リソース名（拡張子なし）
     * @return YAML トップレベル Map（キー: セクション名、値: セクションデータ）
     * @throws IllegalStateException ファイルを読めない場合、YAML として解析できない場合（重複キーを含む）、ルートがマッピングでない場合
     * @throws YamlSchemaValidationException スキーマ違反（型不正・required フィールド漏れ・enum 違反など）が検出された場合
     */
    public static Map<String, Object> load(String basePath, String resourceName) {
        String filePath = buildFilePath(basePath, resourceName);
        Map<String, Object> cached = YAML_CACHE.get(filePath);
        if (cached != null) {
            return cached;
        }
        Map<String, Object> result = parse(filePath);
        YAML_CACHE.put(filePath, result);
        return result;
    }

    /**
     * 指定した YAML ファイルを、キャッシュを使わずに読み込み、トップレベルの Map を返す。
     *
     * <p>
     * キャッシュを参照も更新もしない。テストの実行中に書き換えられうるテストデータ
     * （取引単体テストの同期応答メッセージ送信の応答電文など）を読み直す場合に使う。
     * キャッシュのキーはファイルパスだけで、ファイルの内容の変化を検知しないため、
     * {@link #load(String, String)} では書き換える前の内容が返る。
     * </p>
     *
     * @param basePath     取得元パス
     * @param resourceName リソース名（拡張子なし）
     * @return YAML トップレベル Map（キー: セクション名、値: セクションデータ）
     * @throws IllegalStateException ファイルを読めない場合、YAML として解析できない場合（重複キーを含む）、ルートがマッピングでない場合
     * @throws YamlSchemaValidationException スキーマ違反が検出された場合
     */
    public static Map<String, Object> loadWithoutCache(String basePath, String resourceName) {
        return parse(buildFilePath(basePath, resourceName));
    }

    /**
     * YAML ファイルを読み、スキーマで検証して、トップレベルの Map を返す。
     *
     * @param filePath YAML ファイルのパス
     * @return YAML トップレベル Map（空ファイルの場合は空の Map）
     * @throws IllegalStateException ファイルを読めない場合、YAML として解析できない場合（重複キーを含む）、
     *                               ルートがマッピングでない場合
     * @throws YamlSchemaValidationException スキーマに違反する場合
     */
    private static Map<String, Object> parse(String filePath) {
        Load loader = new Load(loadSettings());
        try (FileInputStream in = new FileInputStream(new File(filePath))) {
            Object loaded = loader.loadFromInputStream(in);
            if (loaded == null) {
                return Collections.emptyMap();
            }
            if (!(loaded instanceof Map)) {
                throw new IllegalStateException(
                        "YAML root must be a mapping, but was "
                                + loaded.getClass().getSimpleName() + ". file=" + filePath);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) loaded;
            JsonNode jsonNode = OBJECT_MAPPER.valueToTree(result);
            Set<ValidationMessage> errors = JSON_SCHEMA.validate(jsonNode);
            if (!errors.isEmpty()) {
                throw new YamlSchemaValidationException(filePath, new ArrayList<>(errors));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load YAML file: " + filePath, e);
        } catch (YamlEngineException e) {
            throw new IllegalStateException("Failed to parse YAML file: " + filePath, e);
        }
    }

    /**
     * データコンテナが存在するか判定する。
     *
     * <p>
     * YAML 形式のデータコンテナは {@code <basePath>/<名前>} ディレクトリである
     * （Excel 形式の {@code <basePath>/<名前>.xls} に相当する）。
     * 名前は resourceName の最後の {@code "/"} より前の部分とし、
     * resourceName に {@code "/"} が含まれない場合は resourceName 全体を名前とする。
     * データコンテナ内のデータセクションが存在するかは判定しない（{@link #isDataExisting} を使う）。
     * </p>
     *
     * @param basePath     取得元パス
     * @param resourceName リソース名（拡張子なし）
     * @return データコンテナのディレクトリが存在する場合は {@code true}
     */
    public static boolean isResourceExisting(String basePath, String resourceName) {
        return new File(buildContainerPath(basePath, resourceName)).isDirectory();
    }

    /**
     * データセクション（{@code <basePath>/<resourceName>.yaml}。Excel 形式のシートに相当する）が、
     * 通常のファイルとして存在するか判定する。
     *
     * @param basePath     取得元パス
     * @param resourceName リソース名（拡張子なし）
     * @return YAML ファイルが存在する場合は {@code true}、存在しない場合は {@code false}
     */
    public static boolean isDataExisting(String basePath, String resourceName) {
        return new File(buildFilePath(basePath, resourceName)).isFile();
    }
}
