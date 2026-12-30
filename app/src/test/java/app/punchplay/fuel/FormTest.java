package app.punchplay.fuel;

import static org.junit.Assert.*;
import org.junit.Test;

public class FormTest {
    private static void type(Form f, int field, String s) { f.pick(field); for (char c : s.toCharArray()) f.press(c); }

    @Test public void priceKnownAmountTyped() { Form f = new Form(100, 24318); type(f, Form.PAID, "1300"); assertEquals("13", f.text[Form.LITRES]); assertNull(f.wrong(37, 24094)); }
    @Test public void litresAndAmountFromTheBillGiveThePrice() { Form f = new Form(100, 24318); type(f, Form.LITRES, "12.5"); assertEquals("1250", f.text[Form.PAID]); type(f, Form.PAID, "1300"); assertEquals("104", f.text[Form.PRICE]); }
    @Test public void aNewPriceChangesTheLitresNotTheBill() { Form f = new Form(100, 24318); type(f, Form.PAID, "1040"); type(f, Form.PRICE, "104"); assertEquals("10", f.text[Form.LITRES]); assertEquals("1040", f.text[Form.PAID]); }
    @Test public void roundSums() { Form f = new Form(100, 24318); f.full = true; f.amount(500); assertEquals("5", f.text[Form.LITRES]); assertFalse("a round sum is seldom a full tank", f.full); f.press('7'); assertEquals("starts afresh", "7", f.text[Form.PAID]); }
    @Test public void keys() { Form f = new Form(0, 0); type(f, Form.LITRES, ".5"); assertEquals("0.5", f.text[0]); type(f, Form.LITRES, "12.345"); assertEquals("12.34", f.text[0]); f.press('x'); assertEquals("12.3", f.text[0]); type(f, Form.ODOMETER, "24.318"); assertEquals("24318", f.text[3]); type(f, Form.PAID, "007"); assertEquals("7", f.text[2]); }
    @Test public void saysWhatIsWrong() {
        Form f = new Form(100, 24000);
        assertEquals("Type the litres or the amount", f.wrong(37, 24094)[0]);
        type(f, Form.PAID, "2000"); assertEquals("Check the odometer", f.wrong(37, 24094)[0]);
        type(f, Form.PAID, "9000"); assertEquals("More than the tank holds", f.wrong(37, 0)[0]);
        Form g = new Form(0, 24318); type(g, Form.LITRES, "20"); assertEquals("Type the price or the total", g.wrong(37, 0)[0]);
    }
}
