package nablarch.test.core.reader;

import nablarch.test.core.db.BasicDefaultValues;
import nablarch.test.core.db.DbInfo;
import nablarch.test.core.db.DefaultValues;
import nablarch.test.core.db.TableData;
import nablarch.test.core.file.DataFile;
import nablarch.test.core.messaging.MessagePool;
import nablarch.test.core.messaging.RequestTestingMessagePool;
import nablarch.test.core.reader.yaml.InterpreterResolver;
import nablarch.test.core.reader.yaml.YamlFileBuilder;
import nablarch.test.core.reader.yaml.YamlLoader;
import nablarch.test.core.reader.yaml.YamlMessageBuilder;
import nablarch.test.core.reader.yaml.YamlSection;
import nablarch.test.core.reader.yaml.YamlTableDataBuilder;
import nablarch.test.core.util.interpreter.TestDataInterpreter;

import nablarch.core.log.Logger;
import nablarch.core.log.LoggerManager;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * YAML 形式のテストデータを読み込むパーサ。
 *
 * <p>
 * {@link BasicTestDataParser} を継承し、YAML 形式のテストデータから、本体と同じ
 * {@link TableData}・{@link DataFile}・{@link MessagePool} を組み立てる。
 * </p>
 * <p>
 * {@link TestDataReader} は使用しない（{@link #setTestDataReader} で設定された値は無視する）。
 * {@link TestDataReader#readLine()} は 1 行を {@code List<String>} で返す行ベースの抽象であり、
 * YAML の入れ子構造を表現できないため、行を経由せず {@link TableData} などを直接組み立てる。
 * </p>
 * <p>
 * 本体の {@link BasicTestDataParser} と同じパッケージに置くのは、グループ ID を整形する
 * パッケージプライベートのメソッド（{@code formatGroupId}）を、本体と同じ規則で使うためである。
 * </p>
 *
 * @author kiyotis
 */
public class YamlTestDataParser extends BasicTestDataParser {

    /** ロガー */
    private static final Logger LOGGER = LoggerManager.get(YamlTestDataParser.class);

    /** データベース情報 */
    private DbInfo dbInfo;

    /** データベースのデフォルト値 */
    private DefaultValues defaultValues = new BasicDefaultValues();

    /** インタープリタ */
    private List<TestDataInterpreter> interpreters;

    /** テーブル系のデータのビルダ */
    private YamlTableDataBuilder tableBuilder;

    /** ファイル系のデータのビルダ */
    private YamlFileBuilder fileBuilder;

    /** メッセージ系のデータのビルダ */
    private YamlMessageBuilder messageBuilder;

    /** コンストラクタ。 */
    public YamlTestDataParser() {
        rebuildBuilders();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * {@link TestDataReader} を使わないため、設定された値は無視する。
     * </p>
     */
    @Override
    public void setTestDataReader(TestDataReader testDataReader) {
        LOGGER.logInfo("YamlTestDataParser does not use TestDataReader; the injected value is ignored.");
    }

    /** {@inheritDoc} */
    @Override
    public void setDbInfo(DbInfo dbInfo) {
        this.dbInfo = dbInfo;
        super.setDbInfo(dbInfo);
        rebuildBuilders();
    }

    /** {@inheritDoc} */
    @Override
    public void setInterpreters(List<TestDataInterpreter> interpretersPrototype) {
        this.interpreters = interpretersPrototype;
        super.setInterpreters(interpretersPrototype);
        rebuildBuilders();
    }

    /** {@inheritDoc} */
    @Override
    public void setDefaultValues(DefaultValues defaultValues) {
        this.defaultValues = defaultValues;
        super.setDefaultValues(defaultValues);
        rebuildBuilders();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * YAML 形式のデータコンテナは {@code <basePath>/<名前>} ディレクトリである
     * （Excel 形式の {@code <basePath>/<名前>.xls} に相当する）。
     * 名前は resourceName の最後の {@code "/"} より前の部分とし、
     * resourceName に {@code "/"} が含まれない場合は resourceName 全体を名前とする。
     * データコンテナ内のデータセクション（{@code <名前>/<シート名>.yaml}）が存在するかは判定しない。
     * </p>
     */
    @Override
    public boolean isResourceExisting(String basePath, String resourceName) {
        return YamlLoader.isResourceExisting(basePath, resourceName);
    }

    /**
     * 指定されたパスとリソース名に該当するデータセクションが存在するか判定する。
     *
     * <p>
     * YAML 形式のデータセクションは、YAML ファイル（{@code <basePath>/<resourceName>.yaml}）である。
     * 通常ファイルとして存在するかを判定する。拡張子が {@code .yaml} 以外のファイルは、存在しないものとして扱う。
     * </p>
     *
     * @param basePath 取得元パス
     * @param resourceName リソース名
     * @return YAML ファイルが通常ファイルとして存在する場合、真
     */
    @Override
    public boolean isDataSectionExisting(String basePath, String resourceName) {
        return YamlLoader.isDataExisting(basePath, resourceName);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * データセクション（{@code <path>/<resourceName>.yaml}）が存在しない場合は、
     * 例外を送出せず空リストを返す（準備データが不要なテストで空ファイルを用意させないため）。
     * </p>
     */
    @Override
    public List<TableData> getSetupTableData(String path, String resourceName, String... groupId) {
        if (!YamlLoader.isDataExisting(path, resourceName)) {
            LOGGER.logDebug("Skipping table data initialization because preparation data is not found. resource=["
                    + resourceName + "]");
            return Collections.emptyList();
        }
        Map<String, Object> yaml = YamlLoader.load(path, resourceName);
        String gid = formatGroupId(groupId);
        return tableBuilder.buildTableDataList(yaml, YamlSection.KEY_SETUP_TABLES, gid, false, path);
    }

    /** {@inheritDoc} */
    @Override
    public List<TableData> getExpectedTableData(String path, String resourceName, String... groupId) {
        Map<String, Object> yaml = YamlLoader.load(path, resourceName);
        String gid = formatGroupId(groupId);
        List<TableData> expected = tableBuilder.buildTableDataList(
                yaml, YamlSection.KEY_EXPECTED_TABLES, gid, false, path);
        List<TableData> completed = tableBuilder.buildTableDataList(
                yaml, YamlSection.KEY_EXPECTED_COMPLETE_TABLES, gid, true, path);
        expected.addAll(completed);
        return expected;
    }

    /** {@inheritDoc} */
    @Override
    public List<Map<String, String>> getListMap(String path, String resourceName, String id) {
        Map<String, Object> yaml = YamlLoader.load(path, resourceName);
        return tableBuilder.buildListMapRows(yaml, id, path);
    }

    /** {@inheritDoc} */
    @Override
    public List<DataFile> getSetupFile(String path, String resourceName, String... groupId) {
        Map<String, Object> yaml = YamlLoader.load(path, resourceName);
        String gid = formatGroupId(groupId);
        return fileBuilder.buildDataFileList(yaml, YamlSection.KEY_SETUP_FILES, gid, path);
    }

    /** {@inheritDoc} */
    @Override
    public List<DataFile> getExpectedFile(String path, String resourceName, String... groupId) {
        Map<String, Object> yaml = YamlLoader.load(path, resourceName);
        String gid = formatGroupId(groupId);
        return fileBuilder.buildDataFileList(yaml, YamlSection.KEY_EXPECTED_FILES, gid, path);
    }

    /** {@inheritDoc} */
    @Override
    public MessagePool getMessage(String path, String resourceName, String id) {
        Map<String, Object> yaml = YamlLoader.load(path, resourceName);
        return messageBuilder.buildMessagePool(yaml, YamlSection.KEY_MESSAGES, id, true, path);
    }

    /** {@inheritDoc} */
    @Override
    public MessagePool getMessageWithoutCache(String path, String resourceName, DataType dataType, String id) {
        // テストの実行中に書き換えられうる応答電文を読み直すため、YAML のキャッシュも使わない
        Map<String, Object> yaml = YamlLoader.loadWithoutCache(path, resourceName);
        String sectionKey = YamlSection.dataTypeToSectionKey(dataType);
        boolean useFwHeader = YamlSection.KEY_MESSAGES.equals(sectionKey);
        return messageBuilder.buildMessagePool(yaml, sectionKey, id, useFwHeader, path);
    }

    /** {@inheritDoc} */
    @Override
    public List<RequestTestingMessagePool> getSendSyncMessage(String path, String resourceName,
                                                               String id, DataType dataType) {
        Map<String, Object> yaml = YamlLoader.load(path, resourceName);
        String sectionKey = YamlSection.dataTypeToSectionKey(dataType);
        return messageBuilder.buildSendSyncList(yaml, sectionKey, id, path);
    }

    /** 今の設定で、ビルダを作り直す。 */
    private void rebuildBuilders() {
        InterpreterResolver resolver = InterpreterResolver.withBinaryFile(interpreters);
        tableBuilder = new YamlTableDataBuilder(dbInfo, defaultValues, resolver);
        fileBuilder = new YamlFileBuilder(resolver);
        messageBuilder = new YamlMessageBuilder(resolver);
    }
}
