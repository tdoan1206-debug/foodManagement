package com.foodmanagement.service;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ImageLoaderResourceTest {
    static Stream<String> mappedResources() {
        return Stream.of(
                ImageLoader.CATEGORY_1_MON_CHINH,
                ImageLoader.FOOD_10_KHOAI_TAY_CHIEN,
                ImageLoader.FOOD_12_SALAD_RAU_TRON,
                ImageLoader.FOOD_14_CA_PHE_SUA_DA,
                ImageLoader.FOOD_15_NUOC_EP_CAM,
                ImageLoader.FOOD_16_TRA_TAC,
                ImageLoader.FOOD_17_NUOC_SUOI,
                ImageLoader.FOOD_19_BANH_FLAN,
                ImageLoader.FOOD_20_CHE_KHUC_BACH,
                ImageLoader.FOOD_21_RAU_CAU_DUA,
                ImageLoader.FOOD_22_DAU_HU_SOT_NAM,
                ImageLoader.FOOD_23_COM_CHIEN_RAU_CU,
                ImageLoader.FOOD_24_BUN_XAO_CHAY);
    }

    @ParameterizedTest
    @MethodSource("mappedResources")
    void mappedResourceExists(String resource) {
        assertNotNull(ImageLoaderResourceTest.class.getResource(resource), resource);
    }
}
