package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.oracle.KahluaOracle;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OracleTest {
    @Test
    void oracleWorks() throws Exception {
        Object[] r = KahluaOracle.run("return 1+1");
        assertEquals(2, r.length);
        assertEquals(Boolean.TRUE, r[0]);
        assertEquals(2.0, (Double) r[1], 0.0);
    }
}
