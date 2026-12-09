package retrofix;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class RetroTransformer implements IClassTransformer {

    private static final byte[] LISTMAPS_BYTES = "listmaps.jsp".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] POINTER_BYTES = "getPointerInfo".getBytes(StandardCharsets.US_ASCII);

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || name == null || !name.startsWith("net.minecraft.client.")) {
            return bytes;
        }

        boolean isClientMain = "net.minecraft.client.d".equals(name);
        boolean hasListmaps = containsBytes(bytes, LISTMAPS_BYTES);
        boolean hasPointer = containsBytes(bytes, POINTER_BYTES);

        if (!isClientMain && !hasListmaps && !hasPointer) {
            return bytes;
        }

        ClassNode cn = new ClassNode(Opcodes.ASM4);
        ClassReader cr = new ClassReader(bytes);
        cr.accept(cn, 0);

        boolean modified = false;

        if (isClientMain) {
            modified |= patchIndevDrmAndGameDir(cn);
        }
        if (hasListmaps) {
            modified |= patchListmapsHost(cn);
        }
        if (hasPointer) {
            modified |= patchMousePointerGuard(cn);
        }

        if (!modified) {
            return bytes;
        }

        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static boolean patchIndevDrmAndGameDir(ClassNode cn) {
        boolean changed = false;
        for (MethodNode mn : (List<MethodNode>) cn.methods) {
            // 1. Bypass minecraft.net/?n=...&i=... check in setLevel(World)
            if (mn.desc != null && mn.desc.startsWith("(Lnet/minecraft/a/a/") && mn.desc.endsWith(";)V")) {
                LdcInsnNode qnLdc = findLdcContaining(mn, "?n=");
                if (qnLdc != null) {
                    TryCatchBlockNode tcb = findEnclosingTryCatch(mn, qnLdc);
                    if (tcb != null) {
                        FieldInsnNode worldPut = findWorldPutFieldInRange(mn, tcb.start, tcb.end, cn.name);
                        LabelNode mergeLabel = findMergeLabelAfterTry(mn, tcb.end, tcb.handler);
                        if (worldPut != null && mergeLabel != null) {
                            InsnList patch = new InsnList();
                            patch.add(new VarInsnNode(Opcodes.ALOAD, 0));
                            patch.add(new VarInsnNode(Opcodes.ALOAD, 1));
                            patch.add(new FieldInsnNode(Opcodes.PUTFIELD, worldPut.owner, worldPut.name, worldPut.desc));
                            patch.add(new JumpInsnNode(Opcodes.GOTO, mergeLabel));
                            mn.instructions.insert(tcb.start, patch);
                            changed = true;
                            System.out.println("[RetroFix] Bypassed Indev URL check in " + cn.name + "." + mn.name + mn.desc);
                        }
                    }
                }
            }

            // 2. Infdev getMinecraftDir(): respect --gameDir (Launch.minecraftHome)
            if ("()Ljava/io/File;".equals(mn.desc) && containsLdc(mn, "APPDATA")) {
                InsnList il = new InsnList();
                il.add(new InsnNode(Opcodes.ACONST_NULL));
                il.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "retrofix/RetroTweaker", "resolveGameDir", "(Ljava/io/File;)Ljava/io/File;"));
                il.add(new InsnNode(Opcodes.DUP));
                LabelNode cont = new LabelNode();
                il.add(new JumpInsnNode(Opcodes.IFNULL, cont));
                il.add(new InsnNode(Opcodes.ARETURN));
                il.add(cont);
                il.add(new InsnNode(Opcodes.POP));
                mn.instructions.insert(il);
                changed = true;
                System.out.println("[RetroFix] Injected --gameDir override in " + cn.name + "." + mn.name + mn.desc);
            }

            // 3. Indev run(): respect --gameDir before File.exists()/mkdirs()
            if ("run".equals(mn.name) && "()V".equals(mn.desc) && containsLdc(mn, "APPDATA")) {
                AbstractInsnNode errLdc = findLdcContaining(mn, "The working directory could not be created:");
                if (errLdc != null) {
                    AbstractInsnNode cur = errLdc.getPrevious();
                    while (cur != null) {
                        if (cur instanceof MethodInsnNode) {
                            MethodInsnNode min = (MethodInsnNode) cur;
                            if ("java/io/File".equals(min.owner) && "exists".equals(min.name) && "()Z".equals(min.desc)) {
                                AbstractInsnNode prev = min.getPrevious();
                                if (prev instanceof VarInsnNode && prev.getOpcode() == Opcodes.ALOAD) {
                                    int varIdx = ((VarInsnNode) prev).var;
                                    InsnList il = new InsnList();
                                    il.add(new VarInsnNode(Opcodes.ALOAD, varIdx));
                                    il.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "retrofix/RetroTweaker", "resolveGameDir", "(Ljava/io/File;)Ljava/io/File;"));
                                    il.add(new VarInsnNode(Opcodes.ASTORE, varIdx));
                                    mn.instructions.insertBefore(prev, il);
                                    changed = true;
                                    System.out.println("[RetroFix] Injected --gameDir override in Indev run()");
                                }
                                break;
                            }
                        }
                        cur = cur.getPrevious();
                    }
                }
            }
        }
        return changed;
    }

    @SuppressWarnings("unchecked")
    private static boolean patchListmapsHost(ClassNode cn) {
        boolean changed = false;
        for (MethodNode mn : (List<MethodNode>) cn.methods) {
            AbstractInsnNode listmapsLdc = findLdcContaining(mn, "listmaps.jsp");
            if (listmapsLdc == null) {
                continue;
            }
            AbstractInsnNode cur = listmapsLdc.getPrevious();
            while (cur != null) {
                if (cur instanceof FieldInsnNode && cur.getOpcode() == Opcodes.GETFIELD) {
                    FieldInsnNode fin = (FieldInsnNode) cur;
                    if ("net/minecraft/client/d".equals(fin.owner) && "Ljava/lang/String;".equals(fin.desc)) {
                        mn.instructions.insert(fin, new MethodInsnNode(
                                Opcodes.INVOKESTATIC,
                                "retrofix/RetroTweaker",
                                "rewriteListmapsHost",
                                "(Ljava/lang/String;)Ljava/lang/String;"));
                        changed = true;
                        System.out.println("[RetroFix] Redirected listmaps host in " + cn.name + "." + mn.name + mn.desc);
                        break;
                    }
                }
                cur = cur.getPrevious();
            }
        }
        return changed;
    }

    @SuppressWarnings("unchecked")
    private static boolean patchMousePointerGuard(ClassNode cn) {
        boolean changed = false;
        for (MethodNode mn : (List<MethodNode>) cn.methods) {
            if (!"()V".equals(mn.desc)) {
                continue;
            }
            boolean callsGetPointer = false;
            for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode) {
                    MethodInsnNode m = (MethodInsnNode) insn;
                    if ("java/awt/MouseInfo".equals(m.owner) && "getPointerInfo".equals(m.name)) {
                        callsGetPointer = true;
                        break;
                    }
                }
            }
            if (callsGetPointer) {
                InsnList il = new InsnList();
                il.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/awt/MouseInfo", "getPointerInfo", "()Ljava/awt/PointerInfo;"));
                LabelNode ok = new LabelNode();
                il.add(new JumpInsnNode(Opcodes.IFNONNULL, ok));
                il.add(new InsnNode(Opcodes.RETURN));
                il.add(ok);
                mn.instructions.insert(il);
                changed = true;
            }
        }
        return changed;
    }

    private static LdcInsnNode findLdcContaining(MethodNode mn, String needle) {
        for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LdcInsnNode) {
                Object cst = ((LdcInsnNode) insn).cst;
                if (cst instanceof String && ((String) cst).contains(needle)) {
                    return (LdcInsnNode) insn;
                }
            }
        }
        return null;
    }

    private static boolean containsLdc(MethodNode mn, String exact) {
        for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LdcInsnNode) {
                Object cst = ((LdcInsnNode) insn).cst;
                if (exact.equals(cst)) {
                    return true;
                }
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static TryCatchBlockNode findEnclosingTryCatch(MethodNode mn, AbstractInsnNode target) {
        int idx = mn.instructions.indexOf(target);
        for (TryCatchBlockNode tcb : (List<TryCatchBlockNode>) mn.tryCatchBlocks) {
            int s = mn.instructions.indexOf(tcb.start);
            int e = mn.instructions.indexOf(tcb.end);
            if (s <= idx && idx <= e) {
                return tcb;
            }
        }
        return null;
    }

    private static FieldInsnNode findWorldPutFieldInRange(MethodNode mn, LabelNode start, LabelNode end, String owner) {
        for (AbstractInsnNode cur = start; cur != null && cur != end; cur = cur.getNext()) {
            if (cur instanceof FieldInsnNode && cur.getOpcode() == Opcodes.PUTFIELD) {
                FieldInsnNode fin = (FieldInsnNode) cur;
                if (owner.equals(fin.owner) && fin.desc != null && fin.desc.startsWith("Lnet/minecraft/a/a/")) {
                    return fin;
                }
            }
        }
        return null;
    }

    private static LabelNode findMergeLabelAfterTry(MethodNode mn, LabelNode end, LabelNode handler) {
        // Look for GOTO between try end and catch handler
        for (AbstractInsnNode cur = end; cur != null && cur != handler; cur = cur.getNext()) {
            if (cur instanceof JumpInsnNode && cur.getOpcode() == Opcodes.GOTO) {
                return ((JumpInsnNode) cur).label;
            }
        }
        // Fallback: insert a new LabelNode right after the catch handler's POP
        for (AbstractInsnNode cur = handler.getNext(); cur != null; cur = cur.getNext()) {
            if (cur instanceof LabelNode || cur instanceof LineNumberNode) {
                continue;
            }
            LabelNode merge = new LabelNode();
            mn.instructions.insert(cur, merge);
            return merge;
        }
        return null;
    }

    private static boolean containsBytes(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
