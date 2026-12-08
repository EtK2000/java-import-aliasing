package com.etk2000.jia.consumer;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declaration-applicable (not {@code @Target(TYPE_USE)}-only) on purpose: {@link Demo} relies on a
 * leading {@code @Nullable} on an aliased type binding to the declaration so the alias still rewrites.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.LOCAL_VARIABLE, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Nullable {
}