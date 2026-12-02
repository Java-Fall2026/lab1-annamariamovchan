package ua.fitness.loader;

/** A record that was not added: its 1-based position in the file (0 = the whole file) and the reason. */
public record RejectedRecord(int recordNumber, String reason) {
}