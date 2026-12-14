package com.hiyedev.kompa.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;

import org.junit.Test;

public class CommandParserTest {

    /** Lunes 14 de diciembre de 2026, 10:00. */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 10, 0);
    private final CommandParser parser = new CommandParser();

    private Command parse(String text) {
        return parser.parse(text, NOW);
    }

    private void assertEvent(String text, String title, LocalDate date, LocalTime time) {
        Command c = parse(text);
        assertEquals(text, Command.Type.CREATE_EVENT, c.type);
        assertEquals(text, title, c.title);
        assertEquals(text, date, c.date);
        assertEquals(text, time, c.time);
    }

    // ---------- Lista ----------

    @Test
    public void apuntaEnLaLista() {
        Command c = parse("Apunta leche en la lista de la compra");
        assertEquals(Command.Type.ADD_ITEMS, c.type);
        assertEquals(Arrays.asList("Leche"), c.items);
    }

    @Test
    public void anadeVariosALaLista() {
        Command c = parse("añade a la lista pan, huevos y tomates");
        assertEquals(Command.Type.ADD_ITEMS, c.type);
        assertEquals(Arrays.asList("Pan", "Huevos", "Tomates"), c.items);
    }

    @Test
    public void seHaAcabado() {
        Command c = parse("se ha acabado la leche");
        assertEquals(Command.Type.ADD_ITEMS, c.type);
        assertEquals(Arrays.asList("Leche"), c.items);
    }

    @Test
    public void conPalabraDeActivacion() {
        Command c = parse("Ok asistente, pon papel higiénico en la lista por favor.");
        assertEquals(Command.Type.ADD_ITEMS, c.type);
        assertEquals(Arrays.asList("Papel higiénico"), c.items);
    }

    @Test
    public void apuntaSinDecirLista() {
        Command c = parse("apunta garrafa de agua");
        assertEquals(Command.Type.ADD_ITEMS, c.type);
        assertEquals(Arrays.asList("Garrafa de agua"), c.items);

        c = parse("Añade también pan y una docena de huevos");
        assertEquals(Command.Type.ADD_ITEMS, c.type);
        assertEquals(Arrays.asList("Pan", "Docena de huevos"), c.items);
    }

    @Test
    public void apuntaConFechaSigueSiendoEvento() {
        assertEvent("apunta dentista el jueves a las 6", "Dentista",
                LocalDate.of(2026, 12, 17), LocalTime.of(18, 0));
        assertEquals(Command.Type.MISSING_DATE, parse("apunta en la agenda revisión del coche").type);
    }

    @Test
    public void quitarDeLaLista() {
        Command c = parse("quita los huevos de la lista");
        assertEquals(Command.Type.REMOVE_ITEMS, c.type);
        assertEquals(Arrays.asList("Huevos"), c.items);
    }

    @Test
    public void leerYVaciar() {
        assertEquals(Command.Type.READ_LIST, parse("¿Qué hay en la lista?").type);
        assertEquals(Command.Type.READ_LIST, parse("qué tengo que comprar").type);
        assertEquals(Command.Type.CLEAR_LIST, parse("vacía la lista").type);
    }

    // ---------- Agenda ----------

    @Test
    public void diaDeLaSemanaYHoraAmbigua() {
        assertEvent("agenda dentista el jueves a las 6", "Dentista",
                LocalDate.of(2026, 12, 17), LocalTime.of(18, 0));
    }

    @Test
    public void recuerdameManana() {
        assertEvent("recuérdame llamar a mamá mañana a las 10 y media", "Llamar a mamá",
                LocalDate.of(2026, 12, 15), LocalTime.of(10, 30));
    }

    @Test
    public void fechaAlPrincipio() {
        assertEvent("el viernes a las 9 de la noche cena con Ana", "Cena con Ana",
                LocalDate.of(2026, 12, 18), LocalTime.of(21, 0));
    }

    @Test
    public void diaYMesConMinutos() {
        assertEvent("ponme una cita con el médico el 22 de diciembre a las 11:15", "Cita con el médico",
                LocalDate.of(2026, 12, 22), LocalTime.of(11, 15));
    }

    @Test
    public void momentoDelDia() {
        assertEvent("reunión de equipo pasado mañana por la tarde", "Reunión de equipo",
                LocalDate.of(2026, 12, 16), LocalTime.of(17, 0));
    }

    @Test
    public void todoElDiaYCambioDeAnio() {
        assertEvent("cumpleaños de Laura el 3 de enero", "Cumpleaños de Laura",
                LocalDate.of(2027, 1, 3), null);
    }

    @Test
    public void horaPasadaVaAManana() {
        assertEvent("a las 8 tengo que ir al gimnasio", "Ir al gimnasio",
                LocalDate.of(2026, 12, 15), LocalTime.of(8, 0));
    }

    @Test
    public void formatoPm() {
        assertEvent("agenda dentista a las 5 p. m.", "Dentista",
                LocalDate.of(2026, 12, 14), LocalTime.of(17, 0));
    }

    @Test
    public void menosCuarto() {
        assertEvent("recuérdame mañana a las 7 menos cuarto sacar la basura", "Sacar la basura",
                LocalDate.of(2026, 12, 15), LocalTime.of(18, 45));
    }

    @Test
    public void estaTarde() {
        assertEvent("recuérdame esta tarde regar las plantas", "Regar las plantas",
                LocalDate.of(2026, 12, 14), LocalTime.of(17, 0));
    }

    @Test
    public void dentroDeDias() {
        assertEvent("en la agenda revisión del coche dentro de 3 días", "Revisión del coche",
                LocalDate.of(2026, 12, 17), null);
    }

    @Test
    public void numerosEnLetra() {
        assertEvent("agenda partido de fútbol sala el miércoles a las nueve", "Partido de fútbol sala",
                LocalDate.of(2026, 12, 16), LocalTime.of(9, 0));
    }

    @Test
    public void faltaFecha() {
        Command c = parse("agenda la revisión del coche");
        assertEquals(Command.Type.MISSING_DATE, c.type);
        assertEquals("Revisión del coche", c.title);
        assertNull(c.date);
    }

    @Test
    public void noEntendido() {
        assertEquals(Command.Type.UNKNOWN, parse("cuéntame un chiste").type);
        assertEquals(Command.Type.UNKNOWN, parse("").type);
    }
}
