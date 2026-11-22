package nablarch.test.core.messaging;

import nablarch.fw.messaging.MessageSenderSettings;
import nablarch.fw.messaging.SyncMessage;
import nablarch.test.core.reader.YamlTestDataParser;
import nablarch.test.support.SystemRepositoryResource;
import nablarch.test.support.db.helper.DatabaseTestRunner;
import org.junit.After;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;

/**
 * YAML 形式のテストデータを、リクエスト単体テストの HTTPメッセージ送信のモックアップクラス
 * （{@link RequestTestingMessagingClient}）で読むテスト。
 *
 * <p>
 * {@link RequestTestingMessagingClient} は、テストクラスに対応する YAML から、応答電文と要求電文の期待値を
 * コンポーネント設定ファイルの {@code testDataParser} で読む。読むときに、パーサを
 * {@link nablarch.test.core.reader.BasicTestDataParser} にキャストする（{@code RequestTestingSendSyncSupport}）。
 * テストデータは {@code YamlRequestTestingMessagingClientTest/sendSync.yaml}。
 * </p>
 */
@RunWith(DatabaseTestRunner.class)
public class YamlRequestTestingMessagingClientTest {

    @ClassRule
    public static SystemRepositoryResource repositoryResource = new SystemRepositoryResource("unit-test.xml");

    /** テストデータの名前（YAML 形式ではファイル名）。 */
    private static final String SHEET_NAME = "sendSync";

    @After
    public void after() {
        RequestTestingMessagingClient.clearSendingMessageCache();
        YamlTestDataParser.clearCacheForTest();
    }

    /**
     * YAML の応答電文が返り、送信した要求電文が YAML の期待値と一致すること。
     */
    @Test
    public void sendSyncReturnsResponseAndRequestMatchesExpected() {
        // Given
        RequestTestingMessagingClient.initializeForRequestUnitTesting(
                getClass(), SHEET_NAME, "1", "resp1", "req1");

        // When
        SyncMessage response = sendSync("REQUEST002");

        // Then
        assertThat(response.getDataRecord().get("RESULT_KEY"), is((Object) "RESPONSE02"));
        RequestTestingMessagingClient.assertSendingMessage(getClass(), SHEET_NAME, "1", "req1");
    }

    /**
     * 送信した要求電文が YAML の期待値と異なる場合、アサーションが失敗すること。
     */
    @Test
    public void assertSendingMessageFailsWhenRequestDiffersFromExpected() {
        // Given
        RequestTestingMessagingClient.initializeForRequestUnitTesting(
                getClass(), SHEET_NAME, "1", "resp2", "req2");
        sendSync("REQUEST002");

        // When / Then
        try {
            RequestTestingMessagingClient.assertSendingMessage(getClass(), SHEET_NAME, "1", "req2");
            fail("AssertionError must be thrown.");
        } catch (AssertionError e) {
            assertThat(e.getMessage(), containsString("UNEXPECTED"));
        }
    }

    /**
     * {@link RequestTestingMessagingClient} で要求電文を送信する。
     *
     * @param requestKey 要求電文の値
     * @return 応答電文
     */
    private static SyncMessage sendSync(String requestKey) {
        Map<String, Object> record = new HashMap<String, Object>();
        record.put("REQUEST_KEY", requestKey);
        return new RequestTestingMessagingClient().sendSync(
                mock(MessageSenderSettings.class), new SyncMessage("RMYAML0002").addDataRecord(record));
    }
}
