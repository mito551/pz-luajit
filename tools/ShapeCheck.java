import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Compares a shadow class file's member set with the stock one.
 *  Usage: java tools/ShapeCheck.java <stock jar> <class file>...
 *  Exits non-zero unless each class file has exactly the fields and methods
 *  (name, descriptor, access flags) of the same-named class in the stock jar
 *  and no NestMembers or BootstrapMethods attribute. */
public class ShapeCheck {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("usage: ShapeCheck <stock jar> <class file>...");
            System.exit(2);
        }
        boolean ok = true;
        try (ZipFile jar = new ZipFile(args[0])) {
            for (int i = 1; i < args.length; i++) {
                ok &= check(jar, Path.of(args[i]));
            }
        }
        System.exit(ok ? 0 : 1);
    }

    static boolean check(ZipFile jar, Path file) throws Exception {
        byte[] mine = Files.readAllBytes(file);
        String path = file.toString().replace('\\', '/');
        int at = path.indexOf("se/krka/");
        if (at < 0) at = path.indexOf("org/luaj/");
        String internal = path.substring(Math.max(at, 0), path.length() - ".class".length());

        ZipEntry entry = jar.getEntry(internal + ".class");
        if (entry == null) {
            System.out.println("MISSING STOCK CLASS " + internal);
            return false;
        }
        byte[] stock = jar.getInputStream(entry).readAllBytes();

        ClassModel a = ClassFile.of().parse(mine);
        ClassModel b = ClassFile.of().parse(stock);
        Set<String> mineMembers = members(a);
        Set<String> stockMembers = members(b);

        boolean ok = true;
        for (String m : stockMembers) {
            if (!mineMembers.contains(m)) {
                System.out.println(internal + ": missing " + m);
                ok = false;
            }
        }
        for (String m : mineMembers) {
            if (!stockMembers.contains(m)) {
                System.out.println(internal + ": extra " + m);
                ok = false;
            }
        }
        for (ClassModel cm : List.of(a)) {
            for (var attr : cm.attributes()) {
                String name = attr.attributeName().toString();
                if (name.equals("NestMembers") || name.equals("BootstrapMethods")) {
                    System.out.println(internal + ": forbidden attribute " + name);
                    ok = false;
                }
            }
        }
        return ok;
    }

    static Set<String> members(ClassModel cm) {
        TreeSet<String> out = new TreeSet<>();
        for (var f : cm.fields()) {
            out.add("field " + f.fieldName().stringValue() + " " + f.fieldType().stringValue()
                    + " " + flags(f.flags().flags()));
        }
        for (var m : cm.methods()) {
            out.add("method " + m.methodName().stringValue() + " " + m.methodType().stringValue()
                    + " " + flags(m.flags().flags()));
        }
        return out;
    }

    static String flags(java.util.Collection<java.lang.reflect.AccessFlag> flags) {
        List<String> names = new ArrayList<>();
        for (var f : flags) {
            if (f.name().equals("Synthetic") || f.name().equals("Mandated")) continue;
            names.add(f.name());
        }
        names.sort(String::compareTo);
        return String.join(",", names);
    }
}
