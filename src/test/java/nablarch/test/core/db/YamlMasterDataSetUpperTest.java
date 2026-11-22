package nablarch.test.core.db;

import nablarch.test.core.reader.YamlTestDataParser;
import nablarch.test.support.SystemRepositoryResource;
import nablarch.test.support.db.helper.DatabaseTestRunner;
import nablarch.test.support.db.helper.VariousDbTestHelper;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.fail;

/**
 * YAML 形式用のパーサを設定したときの {@link MasterDataSetUpper} のテスト。
 *
 * <p>
 * ファイルの形式は拡張子で、読み込むパーサはコンポーネント設定で別々に決まる。
 * YAML 形式用のパーサが読み込む単位（YAML ファイル。Excel 形式のファイルでは {@code <名前>/<シート名>.yaml}、
 * それ以外のファイルでは {@code <名前>.yaml}。名前は拡張子を除いたファイル名）が1つも無い場合は、例外になることを確かめる。
 * </p>
 */
@RunWith(DatabaseTestRunner.class)
public class YamlMasterDataSetUpperTest {

    @ClassRule
    public static SystemRepositoryResource repositoryResource = new SystemRepositoryResource("unit-test.xml");

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private static final String DIR = "src/test/java/nablarch/test/core/db/YamlMasterDataSetUpperTest/";

    @BeforeClass
    public static void beforeClass() {
        VariousDbTestHelper.createTable(TestTable.class);
    }

    @After
    public void after() {
        YamlTestDataParser.clearCacheForTest();
    }

    /**
     * YAML 形式のマスタデータファイルのデータが、データベースに投入されること。
     */
    @Test
    public void setUpMasterDataFromYamlFile() {
        // Given
        VariousDbTestHelper.delete(TestTable.class);
        File masterDataFile = new File(DIR + "MASTER_DATA.yaml");

        // When
        new MasterDataSetUpper(Collections.singletonList(masterDataFile), null).setUpMasterData();

        // Then
        List<TestTable> actual = VariousDbTestHelper.findAll(TestTable.class, "pkCol1");
        assertThat(actual.size(), is(2));
        assertThat(actual.get(0).pkCol1, is("00001"));
        assertThat(actual.get(0).pkCol2, is(1L));
        assertThat(actual.get(0).varchar2Col, is("マスタ1"));
        assertThat(actual.get(0).numberCol, is(10L));
        assertThat(actual.get(0).numberCol2.compareTo(new BigDecimal("1.5")), is(0));
        assertThat(actual.get(1).pkCol1, is("00002"));
        assertThat(actual.get(1).varchar2Col, is("マスタ2"));
    }

    /**
     * テーブルを1つも記述していない YAML 形式のマスタデータファイル（コメントだけのファイル）の場合、
     * 読み込み単位のファイルは存在するため、例外にならずに0件になること。
     */
    @Test
    public void getAllTableDataFromYamlFileWithoutTable() {
        assertNoTable(new File(DIR + "NO_TABLE.yaml"));
    }

    /**
     * {@code setup_tables} が空の YAML 形式のマスタデータファイルの場合、例外にならずに0件になること。
     */
    @Test
    public void getAllTableDataFromYamlFileWithEmptySetupTables() {
        assertNoTable(new File(DIR + "EMPTY_SETUP_TABLES.yaml"));
    }

    /**
     * 例外にならずに、テーブルデータが0件になることを検証する。
     *
     * @param masterDataFile マスタデータファイル
     */
    private static void assertNoTable(File masterDataFile) {
        List<TableData> actual = new MasterDataSetUpper(Collections.singletonList(masterDataFile), null)
                .getAllTableData(masterDataFile);
        assertThat(actual.isEmpty(), is(true));
    }

    /**
     * YAML 形式用のパーサに Excel 形式のマスタデータファイルを渡した場合、例外になること。
     *
     * @throws Exception 予期しない例外
     */
    @Test
    public void throwsWhenExcelFileIsGiven() throws Exception {
        // Given
        File masterDataFile = new File(temporaryFolder.getRoot(), "MASTER_DATA.xls");
        HSSFWorkbook workbook = new HSSFWorkbook();
        workbook.createSheet("TEST_TABLE");
        OutputStream out = new FileOutputStream(masterDataFile);
        try {
            workbook.write(out);
        } finally {
            out.close();
        }

        assertThrowsNoDataSection(masterDataFile);
    }

    /**
     * YAML 形式用のパーサに、拡張子が {@code .yml} の YAML 形式のマスタデータファイルを渡した場合、例外になること。
     */
    @Test
    public void throwsWhenYmlFileIsGiven() {
        assertThrowsNoDataSection(new File(DIR + "MASTER_DATA_YML.yml"));
    }

    /**
     * データセクションが存在しないことを示す例外になることを検証する。
     *
     * @param masterDataFile マスタデータファイル
     */
    private static void assertThrowsNoDataSection(File masterDataFile) {
        try {
            new MasterDataSetUpper(Collections.singletonList(masterDataFile), null).getAllTableData(masterDataFile);
            fail("IllegalArgumentException must be thrown.");
        } catch (IllegalArgumentException e) {
            assertThat(e.getMessage(),
                    containsString("no data was found in the master data file for the configured testDataParser."));
            assertThat(e.getMessage(), containsString("file=[" + masterDataFile.getAbsolutePath() + "]"));
            assertThat(e.getMessage(), containsString("testDataParser=[" + YamlTestDataParser.class.getName() + "]"));
            assertThat(e.getCause(), is(nullValue()));
        }
    }
}
