package qtouch;

/**
 * ============================================================
 * QTouchException - Custom Exception for QTouch Application
 * ============================================================
 * <p>
 * Custom exception class for handling application-specific
 * errors in the QTouch Quantum Gate Simulator. Extends the
 * standard Exception class to provide meaningful error messages.
 * </p>
 *
 * @author  Nissen And Ibrahim
 * @version 2.0
 * @since   2.0
 * @course  CST8221 - JAP, Algonquin College
 */
public class QTouchException extends Exception {
    
    private static final long serialVersionUID = 1L;
    
    // ============================================================
    // CONSTRUCTORS
    // ============================================================
    
    /**
     * Constructs a new QTouchException with no detail message.
     */
    public QTouchException() {
        super();
    }
    
    /**
     * Constructs a new QTouchException with the specified detail message.
     *
     * @param message the detail message explaining the exception
     */
    public QTouchException(String message) {
        super(message);
    }
    
    /**
     * Constructs a new QTouchException with the specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause of this exception
     */
    public QTouchException(String message, Throwable cause) {
        super(message, cause);
    }
    
    /**
     * Constructs a new QTouchException with the specified cause.
     *
     * @param cause the cause of this exception
     */
    public QTouchException(Throwable cause) {
        super(cause);
    }
    
    // ============================================================
    // UTILITY METHODS
    // ============================================================
    
    /**
     * Returns a formatted error message suitable for display.
     *
     * @return formatted error message
     */
    public String getFormattedMessage() {
        String msg = getMessage();
        if (msg == null || msg.isEmpty()) {
            return "An unknown error occurred in QTouch";
        }
        return "QTouch Error: " + msg;
    }
    
    /**
     * Creates a QTouchException for invalid qubit index.
     *
     * @param qubit the invalid qubit index
     * @param max the maximum valid index
     * @return configured exception
     */
    public static QTouchException invalidQubit(int qubit, int max) {
        return new QTouchException(
            "Invalid qubit index: " + qubit + ". Must be between 0 and " + max
        );
    }
    
    /**
     * Creates a QTouchException for invalid position index.
     *
     * @param position the invalid position index
     * @param max the maximum valid index
     * @return configured exception
     */
    public static QTouchException invalidPosition(int position, int max) {
        return new QTouchException(
            "Invalid position index: " + position + ". Must be between 0 and " + max
        );
    }
    
    /**
     * Creates a QTouchException for invalid gate type.
     *
     * @param gate the invalid gate name
     * @return configured exception
     */
    public static QTouchException invalidGate(String gate) {
        return new QTouchException(
            "Invalid gate type: " + gate
        );
    }
    
    /**
     * Creates a QTouchException for wrong mode operation.
     *
     * @param operation the attempted operation
     * @param currentMode the current mode
     * @param requiredMode the required mode
     * @return configured exception
     */
    public static QTouchException wrongMode(String operation, String currentMode, String requiredMode) {
        return new QTouchException(
            "Cannot perform '" + operation + "' in " + currentMode + " mode. " +
            "Required mode: " + requiredMode
        );
    }
    
    /**
     * Creates a QTouchException for multi-qubit gate validation.
     *
     * @param gate the gate name
     * @param requiredQubits number of qubits required
     * @return configured exception
     */
    public static QTouchException multiQubitGateError(String gate, int requiredQubits) {
        return new QTouchException(
            "Gate " + gate + " requires " + requiredQubits + " qubits to be selected"
        );
    }
}
