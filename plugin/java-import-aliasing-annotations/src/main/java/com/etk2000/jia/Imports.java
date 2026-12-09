package com.etk2000.jia;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Container for repeated {@link Import} declarations. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.SOURCE)
public @interface Imports {
	/** {@return the repeated declarations; javac creates this container, so you never write it yourself} */
	Import[] value();
}