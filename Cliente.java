import java.io.*;
import java.net.*;
import java.util.Scanner;

public class Cliente {
    public static void main(String[] args) {
        String direccionServidor = "localhost";
        int puerto = 5000;

        try (Socket socket = new Socket(direccionServidor, puerto);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
             Scanner consola = new Scanner(System.in)) {

            // HILO DE LECTURA (Fondo)
            // Esto permite que el cliente reciba mensajes de otros aunque no esté tecleando nada.
            Thread hiloLectura = new Thread(() -> {
                try {
                    String mensajeServidor;
                    while ((mensajeServidor = in.readLine()) != null) {
                        System.out.println(mensajeServidor);
                    }
                } catch (IOException e) {
                    System.out.println("\nConexión finalizada con el servidor.");
                }
            });
            hiloLectura.start();

            // BUCLE DE ESCRITURA (Principal)
            String mensajeUsuario;
            while (true) {
                mensajeUsuario = consola.nextLine();
                out.println(mensajeUsuario);

                if (mensajeUsuario.equalsIgnoreCase("SALIR")) {
                    break;
                }
            }

        } catch (IOException e) {
            System.out.println("Error de conexión: " + e.getMessage());
        }
    }
}