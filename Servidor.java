import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.script.*;

public class Servidor {
    // Usamos un mapa para guardar el NombreDeUsuario y su herramienta para enviarle mensajes
    // ConcurrentHashMap es especial para evitar choques cuando muchos hilos lo usan a la vez
    private static Map<String, PrintWriter> clientesConectados = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        int puerto = 5000;
        System.out.println("LOG: Servidor Multihilo iniciado en puerto " + puerto + "...");

        try (ServerSocket serverSocket = new ServerSocket(puerto)) {
            while (true) {
                // El servidor se queda esperando acá
                Socket socketCliente = serverSocket.accept();
                System.out.println("LOG: Nuevo cliente intentando conectar desde " + socketCliente.getInetAddress());
                
                // Cuando alguien se conecta, creamos un Hilo dedicado solo para él y lo arrancamos
                HiloCliente hilo = new HiloCliente(socketCliente);
                new Thread(hilo).start();
            }
        } catch (IOException e) {
            System.out.println("Error en el servidor: " + e.getMessage());
        }
    }

    // --- CLASE INTERNA QUE MANEJA A CADA CLIENTE EN PARALELO ---
    private static class HiloCliente implements Runnable {
        private Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private String nombreUsuario;

        public HiloCliente(Socket socket) {
            this.socket = socket;
        }

        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                // 1. Pedir nombre de usuario apenas se conecta
                out.println("Por favor, ingresá tu nombre de usuario para entrar al chat:");
                String nombreDeseado = in.readLine();
                if (nombreDeseado == null) return;

                // 2. Lógica para nombre único (Le agrega número si ya existe)
                nombreUsuario = generarNombreUnico(nombreDeseado);
                clientesConectados.put(nombreUsuario, out);

                System.out.println("LOG: Cliente registrado como -> " + nombreUsuario);

                // 3. Menú de bienvenida y aviso general
                enviarMenuBienvenida();
                enviarATodos("Servidor: ¡" + nombreUsuario + " se unió al chat!");

                // 4. Bucle principal leyendo lo que escribe este cliente en particular
                String mensaje;
                while ((mensaje = in.readLine()) != null) {
                    System.out.println("LOG [" + nombreUsuario + "]: " + mensaje); // Loguea todo en el servidor

                    if (mensaje.equalsIgnoreCase("SALIR")) {
                        break;
                    } else if (mensaje.startsWith("*TIME")) {
                        String hora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
                        out.println("Servidor: La fecha y hora es " + hora);
                    } else if (mensaje.startsWith("*RESOLVE ")) {
                        String ecuacion = mensaje.substring(9).replace("\"", "");
                        out.println("Servidor Resultado: " + resolverEcuacion(ecuacion));
                    } else if (mensaje.startsWith("*LIST")) {
                        out.println("Servidor: Clientes conectados: " + String.join(", ", clientesConectados.keySet()));
                    } else if (mensaje.startsWith("*ALL ")) {
                        String msgGlobal = mensaje.substring(5);
                        enviarATodos(nombreUsuario + " (A todos): " + msgGlobal);
                    } else if (mensaje.startsWith("*")) { 
                        // Si empieza con asterisco pero no es comando conocido, asumimos que es mensaje privado
                        manejarMensajePrivado(mensaje);
                    } else {
                        out.println("Servidor: Comando no reconocido o formato inválido. Escribí un comando válido (ej: *ALL hola).");
                    }
                }
            } catch (IOException e) {
                System.out.println("LOG: Error con cliente " + nombreUsuario + " - " + e.getMessage());
            } finally {
                // 5. Limpieza cuando el cliente escribe SALIR o cierra la ventana
                if (nombreUsuario != null) {
                    clientesConectados.remove(nombreUsuario);
                    enviarATodos("Servidor: El usuario " + nombreUsuario + " se ha desconectado.");
                    System.out.println("LOG: Cliente desconectado -> " + nombreUsuario);
                }
                try { socket.close(); } catch (IOException e) {}
            }
        }

        // --- MÉTODOS AUXILIARES ---
        private String generarNombreUnico(String base) {
            String nombreTest = base;
            int contador = 1;
            while (clientesConectados.containsKey(nombreTest)) {
                nombreTest = base + contador;
                contador++;
            }
            return nombreTest;
        }

        private void enviarMenuBienvenida() {
            out.println("=================================================");
            out.println("¡Bienvenido al servidor de chat!");
            out.println("Tu nombre asignado es: " + nombreUsuario);
            out.println("--- COMANDOS MÍNIMOS REQUERIDOS ---");
            out.println("*TIME               -> Consultar fecha y hora");
            out.println("*RESOLVE \"2+2\"      -> Resolver matemática");
            out.println("*LIST               -> Ver clientes conectados");
            out.println("*ALL mensaje        -> Enviar mensaje a todos");
            out.println("*NombreUser mensaje -> Mensaje privado a un usuario");
            out.println("SALIR               -> Desconectarse del chat");
            out.println("=================================================");
        }

        private void enviarATodos(String msg) {
            for (PrintWriter escritor : clientesConectados.values()) {
                escritor.println(msg);
            }
        }

        private void manejarMensajePrivado(String mensaje) {
            // Ejemplo: "*Mirko Hola como andas?"
            int primerEspacio = mensaje.indexOf(' ');
            if (primerEspacio != -1) {
                String destinatario = mensaje.substring(1, primerEspacio); // Saca el asterisco
                String texto = mensaje.substring(primerEspacio + 1);

                PrintWriter outDestino = clientesConectados.get(destinatario);
                if (outDestino != null) { // Verificamos si existe el usuario
                    outDestino.println("Privado de [" + nombreUsuario + "]: " + texto);
                    out.println("Mensaje enviado exitosamente a " + destinatario);
                } else {
                    out.println("Servidor Error: El usuario '" + destinatario + "' no existe o no está conectado.");
                }
            } else {
                out.println("Servidor Error: Formato incorrecto. Para privados usá: *Usuario Mensaje");
            }
        }

        private String resolverEcuacion(String ecuacion) {
            try {
                ScriptEngineManager mgr = new ScriptEngineManager();
                ScriptEngine engine = mgr.getEngineByName("JavaScript");
                return engine.eval(ecuacion).toString();
            } catch (Exception e) {
                return "Error al calcular. Formato inválido.";
            }
        }
    }
}