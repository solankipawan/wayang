/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.wayang.api.sql.calcite.converter.functions;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.wayang.basic.data.Record;

/**
 * Accumulator of a {@code COUNT(DISTINCT ...)} call: the distinct argument values seen so far.
 */
class DistinctValues implements Serializable {

    private final Set<List<Object>> values;

    /**
     * Whether this instance was created by {@link #merge(DistinctValues)}. Only then is it owned by a single
     * reduction and may be modified; instances created from a record can be shared, e.g., by several grouping sets.
     */
    private final boolean isMerged;

    private DistinctValues(final Set<List<Object>> values, final boolean isMerged) {
        this.values = values;
        this.isMerged = isMerged;
    }

    /**
     * Creates the accumulator for a single record. As in SQL, records with a {@code NULL} argument are not counted.
     */
    static DistinctValues of(final Record record, final List<Integer> argList) {
        final List<Object> key = new ArrayList<>(argList.size());
        for (final int arg : argList) {
            final Object value = record.getField(arg);
            if (value == null) return new DistinctValues(new HashSet<>(), false);
            // SQL compares decimals regardless of their scale
            key.add(value instanceof BigDecimal ? ((BigDecimal) value).stripTrailingZeros() : value);
        }
        final Set<List<Object>> values = new HashSet<>();
        values.add(key);
        return new DistinctValues(values, false);
    }

    DistinctValues merge(final DistinctValues that) {
        if (this.isMerged && (!that.isMerged || this.values.size() >= that.values.size())) {
            this.values.addAll(that.values);
            return this;
        }
        if (that.isMerged) {
            that.values.addAll(this.values);
            return that;
        }
        final Set<List<Object>> union = new HashSet<>(this.values);
        union.addAll(that.values);
        return new DistinctValues(union, true);
    }

    int count() {
        return this.values.size();
    }
}
