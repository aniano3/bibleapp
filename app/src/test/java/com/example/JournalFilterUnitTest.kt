package com.example

import com.example.data.DomainType
import com.example.ui.components.EntryFilterState
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalFilterUnitTest {

    @Test
    fun selectedSubJournalDoesNotCountAsActiveFilterInsideJournalDomain() {
        val subJournalOnly = EntryFilterState(collectionId = "col_gedichte")
        assertEquals(0, subJournalOnly.activeCount(fixedDomain = DomainType.JOURNAL))
        assertEquals(1, subJournalOnly.activeCount(fixedDomain = null))
    }

    @Test
    fun secondaryFiltersInsideSubJournalAreCounted() {
        val withSecondary = EntryFilterState(
            collectionId = "col_gedichte",
            hasBibleRef = true,
            pinnedOnly = true,
            month = "2026-04"
        )
        assertEquals(3, withSecondary.activeCount(fixedDomain = DomainType.JOURNAL))
    }

    @Test
    fun unassignedSubJournalScopeAlsoExcludedFromActiveBadgeInsideJournal() {
        val unassigned = EntryFilterState(collectionId = EntryFilterState.UNASSIGNED_COLLECTION_ID)
        assertEquals(0, unassigned.activeCount(fixedDomain = DomainType.JOURNAL))
    }
}
