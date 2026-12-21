package com.ninuna.losttales.core;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// What a hook call answers when it fails: what the game would have had without the patch.
final class HookFallback {

    enum Kind {
        NOTHING,
        FALSE,
        TRUE,
        NULL,
        ARGUMENT,
        CONSTANT,
        ORIGINAL,
        CONSTRUCT
    }

    static final HookFallback NOTHING = new HookFallback(Kind.NOTHING, -1, null, null);
    static final HookFallback FALSE = new HookFallback(Kind.FALSE, -1, null, null);
    static final HookFallback TRUE = new HookFallback(Kind.TRUE, -1, null, null);
    static final HookFallback NULL = new HookFallback(Kind.NULL, -1, null, null);

    private final Kind kind;
    private final int argument;
    private final Object constant;
    private final AbstractInsnNode original;

    private HookFallback(Kind kind, int argument, Object constant,
                         AbstractInsnNode original) {
        this.kind = kind;
        this.argument = argument;
        this.constant = constant;
        this.original = original;
    }

    static HookFallback argument(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("no argument " + index);
        }
        return new HookFallback(Kind.ARGUMENT, index, null, null);
    }

    static HookFallback constant(Object value) {
        if (!(value instanceof Integer) && !(value instanceof String)) {
            throw new IllegalArgumentException("a constant fallback must be an int or a string");
        }
        return new HookFallback(Kind.CONSTANT, -1, value, null);
    }

    static HookFallback original(AbstractInsnNode instruction) {
        if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)instruction;
            if (call.getOpcode() == Opcodes.INVOKESPECIAL) {
                throw new IllegalArgumentException(
                        "a private or super call cannot be made again from a hook's guard");
            }
            return new HookFallback(Kind.ORIGINAL, -1, null, new MethodInsnNode(
                    call.getOpcode(), call.owner, call.name, call.desc, call.itf));
        }
        if (instruction instanceof FieldInsnNode
                && (instruction.getOpcode() == Opcodes.GETFIELD
                        || instruction.getOpcode() == Opcodes.GETSTATIC)) {
            FieldInsnNode field = (FieldInsnNode)instruction;
            return new HookFallback(Kind.ORIGINAL, -1, null, new FieldInsnNode(
                    field.getOpcode(), field.owner, field.name, field.desc));
        }
        throw new IllegalArgumentException("only a call or a field read can be repeated");
    }

    static HookFallback construct(String owner, String descriptor) {
        return new HookFallback(Kind.CONSTRUCT, -1, null, new MethodInsnNode(
                Opcodes.INVOKESPECIAL, owner, "<init>", descriptor, false));
    }

    Kind kind() {
        return this.kind;
    }

    int argumentIndex() {
        return this.argument;
    }

    Object constantValue() {
        return this.constant;
    }

    AbstractInsnNode instruction() {
        if (this.original instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)this.original;
            return new MethodInsnNode(call.getOpcode(), call.owner, call.name,
                    call.desc, call.itf);
        }
        if (this.original instanceof FieldInsnNode) {
            FieldInsnNode field = (FieldInsnNode)this.original;
            return new FieldInsnNode(field.getOpcode(), field.owner, field.name,
                    field.desc);
        }
        return null;
    }

    String key() {
        StringBuilder key = new StringBuilder(this.kind.name());
        if (this.kind == Kind.ARGUMENT) {
            key.append(':').append(this.argument);
        } else if (this.kind == Kind.CONSTANT) {
            key.append(':').append(this.constant.getClass().getSimpleName())
                    .append(':').append(this.constant);
        } else if (this.original instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)this.original;
            key.append(':').append(call.getOpcode()).append(':').append(call.owner)
                    .append('.').append(call.name).append(call.desc);
        } else if (this.original instanceof FieldInsnNode) {
            FieldInsnNode field = (FieldInsnNode)this.original;
            key.append(':').append(field.getOpcode()).append(':').append(field.owner)
                    .append('.').append(field.name).append(' ').append(field.desc);
        }
        return key.toString();
    }

    @Override
    public String toString() {
        return key();
    }
}
