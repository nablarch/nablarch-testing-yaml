package nablarch.test.core.messaging;

import nablarch.core.util.FilePathSetting;
import nablarch.fw.messaging.MessageSenderSettings;
import nablarch.fw.messaging.SyncMessage;
import nablarch.test.core.reader.YamlTestDataParser;
import nablarch.test.support.SystemRepositoryResource;
import nablarch.test.support.db.helper.DatabaseTestRunner;
import org.junit.After;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.CoreMatchers.is;
import static org.junit.Assert.assertThat;
import static org.mockito.Mockito.mock;

/**
 * YAML 形式の HTTPメッセージ送信の応答電文のテストデータを、取引単体テストで使うモックアップクラス
 * （{@link MockMessagingClient}）で読むテスト。
 *
 * <p>
 * {@link MockMessagingClient} は、{@code SendSyncSupport} を通して、コンポーネント設定ファイルの
 * {@code messagingTestDataParser}（YAML 形式用のパーサ）で、
 * {@code filePathSetting} の {@code sendSyncTestData} 配下のリクエスト ID ごとのディレクトリから応答電文を読む。
 * </p>
 */
@RunWith(DatabaseTestRunner.class)
public class YamlMockMessagingClientTest {

    @ClassRule
    public static SystemRepositoryResource repositoryResource = new SystemRepositoryResource("unit-test.xml");

    /** テストの中で書き換える応答電文を置くディレクトリ。 */
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @After
    public void after() {
        YamlTestDataParser.clearCacheForTest();
    }

    /**
     * リクエスト ID と同じ名前のディレクトリ配下の YAML から、応答電文を読めること。
     */
    @Test
    public void sendSyncReturnsResponseReadFromYaml() {
        // When
        SyncMessage response = sendSync("RMYAML0001", "REQUEST001");

        // Then
        assertThat(response.getDataRecord().get("RESULT_KEY"), is((Object) "RESPONSE01"));
    }

    /**
     * 応答電文の YAML を書き換えると、書き換えた後の内容を読むこと。
     *
     * <p>
     * 書き換えなければ、2 回目の送信では 2 件目の応答電文を読む（このテストデータには 1 件しか無いため例外になる）。
     * 書き換えた後の 1 件目が返ることで、読み直したことを確かめる。
     * </p>
     *
     * @throws Exception 予期しない例外
     */
    @Test
    public void sendSyncReadsRewrittenYaml() throws Exception {
        // Given
        File yaml = new File(temporaryFolder.newFolder("RMYAML0003"), "message.yaml");
        writeResponse(yaml, "BEFORE0001");
        FilePathSetting original = repositoryResource.getComponent("filePathSetting");
        repositoryResource.addComponent("filePathSetting", filePathSettingFor(temporaryFolder.getRoot()));
        try {
            assertThat(sendSync("RMYAML0003", "REQUEST003").getDataRecord().get("RESULT_KEY"),
                    is((Object) "BEFORE0001"));
            long firstModified = yaml.lastModified();
            writeResponse(yaml, "AFTER00001");
            assertThat(yaml.setLastModified(firstModified + 2000L), is(true));

            // When
            SyncMessage response = sendSync("RMYAML0003", "REQUEST003");

            // Then
            assertThat(response.getDataRecord().get("RESULT_KEY"), is((Object) "AFTER00001"));
        } finally {
            repositoryResource.addComponent("filePathSetting", original);
        }
    }

    /**
     * {@link MockMessagingClient} で要求電文を送信する。
     *
     * @param requestId リクエスト ID
     * @param requestKey 要求電文の値
     * @return 応答電文
     */
    private static SyncMessage sendSync(String requestId, String requestKey) {
        Map<String, Object> record = new HashMap<String, Object>();
        record.put("REQUEST_KEY", requestKey);
        return new MockMessagingClient().sendSync(
                mock(MessageSenderSettings.class), new SyncMessage(requestId).addDataRecord(record));
    }

    /**
     * 応答電文の YAML を書き込む。
     *
     * @param yaml 書き込む先
     * @param resultKey 応答電文の値
     * @throws Exception 書き込みに失敗した場合
     */
    private static void writeResponse(File yaml, String resultKey) throws Exception {
        String content = "response_body_messages:\n"
                + "  - id: RMYAML0003\n"
                + "    directives:\n"
                + "      text-encoding: UTF-8\n"
                + "    records:\n"
                + "      - record_type: Data\n"
                + "        fields:\n"
                + "          - {name: RESULT_KEY, type: 半角, length: 10}\n"
                + "        rows:\n"
                + "          - [\"" + resultKey + "\"]\n";
        Files.write(yaml.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 応答電文のテストデータの読み込み先を、指定したディレクトリにした {@link FilePathSetting} を作る。
     *
     * @param sendSyncTestData 応答電文のテストデータのディレクトリ
     * @return {@link FilePathSetting}
     */
    private static FilePathSetting filePathSettingFor(File sendSyncTestData) {
        Map<String, String> basePathSettings = new HashMap<String, String>();
        basePathSettings.put("sendSyncTestData", "file:" + sendSyncTestData.getPath());
        basePathSettings.put("format", "classpath:nablarch/test/core/messaging/format");
        FilePathSetting setting = new FilePathSetting();
        setting.setBasePathSettings(basePathSettings);
        setting.setFileExtensions(Collections.singletonMap("format", "fmt"));
        return setting;
    }
}
