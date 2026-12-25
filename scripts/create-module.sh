#!/bin/bash

# Dobify Module Generator
# Creates or deletes feature/domain+data modules

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

# Color codes
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Singularize a word (handles common plural patterns)
singularize() {
    local word="$1"
    # Don't singularize words ending in 'ss' (class, boss)
    if [[ "$word" =~ ss$ ]]; then
        echo "$word"
    # -ies → -y (categories → category, entries → entry)
    elif [[ "$word" =~ ies$ ]]; then
        echo "${word%ies}y"
    # -es after ch/sh/x/s/z → remove es (boxes → box, watches → watch)
    elif [[ "$word" =~ (ch|sh|x|s|z)es$ ]]; then
        echo "${word%es}"
    # -ves → -f/-fe (leaves → leaf) - common cases
    elif [[ "$word" =~ ves$ ]]; then
        echo "${word%ves}f"
    # -s → remove s (simple plural)
    elif [[ "$word" =~ s$ ]]; then
        echo "${word%s}"
    else
        echo "$word"
    fi
}

# Pluralize a word (handles common singular patterns)
pluralize() {
    local word="$1"
    # -y after consonant → -ies (category → categories, entry → entries)
    if [[ "$word" =~ [^aeiou]y$ ]]; then
        echo "${word%y}ies"
    # -s, -ss, -sh, -ch, -x, -z → -es (box → boxes, watch → watches)
    elif [[ "$word" =~ (s|ss|sh|ch|x|z)$ ]]; then
        echo "${word}es"
    # -f → -ves (leaf → leaves)
    elif [[ "$word" =~ f$ ]]; then
        echo "${word%f}ves"
    # -fe → -ves (knife → knives)
    elif [[ "$word" =~ fe$ ]]; then
        echo "${word%fe}ves"
    # Default: add -s
    else
        echo "${word}s"
    fi
}

# Convert to PascalCase (singular form for model names)
to_pascal_case() {
    local input="$1"
    input=$(singularize "$input")
    echo "$input" | awk -F'[_-]' '{for(i=1;i<=NF;i++) $i=toupper(substr($i,1,1)) substr($i,2)} 1' OFS=''
}

# Convert to camelCase
to_camel_case() {
    local pascal=$(to_pascal_case "$1")
    echo "$(echo "${pascal:0:1}" | tr '[:upper:]' '[:lower:]')${pascal:1}"
}

# Convert camelCase to snake_case
to_snake_case() {
    echo "$1" | sed 's/\([A-Z]\)/_\1/g' | tr '[:upper:]' '[:lower:]' | sed 's/^_//'
}

# Global arrays for field data
declare -a FIELD_NAMES=()
declare -a FIELD_TYPES=()
declare -a FIELD_NULLABLES=()
declare -a FIELD_SNAKE_CASES=()
declare -a FIELD_SQL_TYPES=()

# Parse a single field definition (name:Type?)
parse_field() {
    local field_def="$1"
    local idx="$2"

    local name="${field_def%%:*}"
    local type_part="${field_def#*:}"
    local nullable="false"
    local base_type="$type_part"

    if [[ "$type_part" == *"?" ]]; then
        nullable="true"
        base_type="${type_part%?}"
    fi

    local snake_case=$(to_snake_case "$name")
    local sql_type
    case "$base_type" in
        String) sql_type="TEXT" ;;
        Int|Long|Boolean) sql_type="INTEGER" ;;
        Double) sql_type="REAL" ;;
        *) sql_type="TEXT" ;;
    esac

    FIELD_NAMES[$idx]="$name"
    FIELD_TYPES[$idx]="$base_type"
    FIELD_NULLABLES[$idx]="$nullable"
    FIELD_SNAKE_CASES[$idx]="$snake_case"
    FIELD_SQL_TYPES[$idx]="$sql_type"
}

# Collect fields interactively
collect_fields() {
    FIELD_NAMES=()
    FIELD_TYPES=()
    FIELD_NULLABLES=()
    FIELD_SNAKE_CASES=()
    FIELD_SQL_TYPES=()

    echo -e "\n${GREEN}Enter business fields (format: fieldName:Type, use ? for nullable)${NC}"
    echo "Supported types: String, Int, Long, Boolean, Double"
    echo "Example: name:String, description:String?, isActive:Boolean"
    echo "You can enter multiple fields comma-separated or one per line."
    echo "Press Enter on empty line when done."
    echo ""

    local idx=0
    while true; do
        read -p "> " field_input

        # Empty line = done
        [ -z "$field_input" ] && break

        # Help
        if [[ "$field_input" == "help" || "$field_input" == "?" ]]; then
            echo "  Format: fieldName:Type or fieldName:Type?"
            echo "  Types: String, Int, Long, Boolean, Double"
            echo "  Add ? for nullable (e.g., description:String?)"
            echo "  Multiple fields: name:String, slug:String, isActive:Boolean"
            continue
        fi

        # Split by comma and process each field
        IFS=',' read -ra fields <<< "$field_input"
        for field in "${fields[@]}"; do
            # Trim whitespace
            field=$(echo "$field" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')

            # Skip empty
            [ -z "$field" ] && continue

            # Validate format
            if [[ ! "$field" =~ ^[a-z][a-zA-Z0-9]*:[A-Z][a-z]+\??$ ]]; then
                echo -e "  ${RED}Invalid format '$field'. Use: fieldName:Type (e.g., name:String)${NC}"
                continue
            fi

            parse_field "$field" "$idx"
            idx=$((idx + 1))
        done
    done

    if [ ${#FIELD_NAMES[@]} -eq 0 ]; then
        echo -e "${YELLOW}No fields entered. Adding default 'name:String' field.${NC}"
        parse_field "name:String" 0
    fi

    # Show summary
    echo -e "\n${GREEN}Fields configured:${NC}"
    for i in "${!FIELD_NAMES[@]}"; do
        local null_label="NOT NULL"
        [ "${FIELD_NULLABLES[$i]}" = "true" ] && null_label="NULLABLE"
        echo "  - ${FIELD_NAMES[$i]}: ${FIELD_TYPES[$i]} ($null_label) -> ${FIELD_SQL_TYPES[$i]}"
    done
    echo ""
}

# Generate SQL column definitions for business fields
generate_sql_fields() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        local null_clause=""
        [ "${FIELD_NULLABLES[$i]}" = "false" ] && null_clause=" NOT NULL"
        result+="    ${FIELD_SNAKE_CASES[$i]} ${FIELD_SQL_TYPES[$i]}${null_clause},\\n"
    done
    printf '%b' "$result"
}

# Generate SQL column names for INSERT (business fields only)
generate_sql_insert_cols() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        [ -n "$result" ] && result+=", "
        result+="${FIELD_SNAKE_CASES[$i]}"
    done
    echo "$result"
}

# Generate SQL placeholders for INSERT
generate_sql_insert_placeholders() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        [ -n "$result" ] && result+=", "
        result+="?"
    done
    echo "$result"
}

# Generate SQL SET clauses for UPDATE
generate_sql_update_set() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        result+="    ${FIELD_SNAKE_CASES[$i]} = ?,\\n"
    done
    printf '%b' "$result"
}

# Generate domain model fields
generate_domain_fields() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        local type="${FIELD_TYPES[$i]}"
        local nullable="${FIELD_NULLABLES[$i]}"
        local default=""
        local type_suffix=""

        if [ "$nullable" = "true" ]; then
            type_suffix="?"
            default=" = null"
        else
            case "$type" in
                String) default=" = \"\"" ;;
                Int|Long) default=" = 0" ;;
                Boolean) default=" = false" ;;
                Double) default=" = 0.0" ;;
            esac
        fi

        result+="    val ${FIELD_NAMES[$i]}: ${type}${type_suffix}${default},\\n"
    done
    printf '%b' "$result"
}

# Generate DTO fields
generate_dto_fields() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        local name="${FIELD_NAMES[$i]}"
        local type="${FIELD_TYPES[$i]}"
        local nullable="${FIELD_NULLABLES[$i]}"
        local type_suffix=""
        local default=""

        if [ "$nullable" = "true" ]; then
            type_suffix="?"
            default=" = null"
        fi

        result+="    val ${name}: ${type}${type_suffix}${default},\\n"
    done
    printf '%b' "$result"
}

# Generate DTO constructor params from domain
generate_dto_constructor_params() {
    local camel_name="$1"
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        result+="        ${FIELD_NAMES[$i]} = ${camel_name}.${FIELD_NAMES[$i]},\\n"
    done
    printf '%b' "$result"
}

# Generate Entity->Domain mapper lines
generate_entity_to_domain() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        local name="${FIELD_NAMES[$i]}"
        local snake="${FIELD_SNAKE_CASES[$i]}"
        local type="${FIELD_TYPES[$i]}"
        local nullable="${FIELD_NULLABLES[$i]}"
        local conversion=""

        case "${type}_${nullable}" in
            String_false|String_true|Long_false|Long_true|Double_false|Double_true)
                conversion="$snake"
                ;;
            Int_false)
                conversion="${snake}.toInt()"
                ;;
            Int_true)
                conversion="${snake}?.toInt()"
                ;;
            Boolean_false)
                conversion="${snake} == 1L"
                ;;
            Boolean_true)
                conversion="${snake}?.let { it == 1L }"
                ;;
        esac

        result+="    ${name} = ${conversion},\\n"
    done
    printf '%b' "$result"
}

# Generate Domain->Entity mapper lines
generate_domain_to_entity() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        local name="${FIELD_NAMES[$i]}"
        local snake="${FIELD_SNAKE_CASES[$i]}"
        local type="${FIELD_TYPES[$i]}"
        local nullable="${FIELD_NULLABLES[$i]}"
        local conversion=""

        case "${type}_${nullable}" in
            String_false|String_true|Long_false|Long_true|Double_false|Double_true)
                conversion="$name"
                ;;
            Int_false)
                conversion="${name}.toLong()"
                ;;
            Int_true)
                conversion="${name}?.toLong()"
                ;;
            Boolean_false)
                conversion="if (${name}) 1L else 0L"
                ;;
            Boolean_true)
                conversion="${name}?.let { if (it) 1L else 0L }"
                ;;
        esac

        result+="    ${snake} = ${conversion},\\n"
    done
    printf '%b' "$result"
}

# Generate DAO insert params for business fields
generate_dao_insert_params() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        result+="            ${FIELD_SNAKE_CASES[$i]} = entity.${FIELD_SNAKE_CASES[$i]},\\n"
    done
    printf '%b' "$result"
}

# Generate DAO update params for business fields
generate_dao_update_params() {
    local result=""
    for i in "${!FIELD_NAMES[@]}"; do
        result+="            ${FIELD_SNAKE_CASES[$i]} = entity.${FIELD_SNAKE_CASES[$i]},\\n"
    done
    printf '%b' "$result"
}

# camelCase plural (categories -> categories, order -> orders)
to_camel_plural() {
    local p=$(pluralize "$(to_pascal_case "$1")")
    echo "$(echo "${p:0:1}" | tr '[:upper:]' '[:lower:]')${p:1}"
}

# Convert camelCase/snake field name to "Title Case" label (isActive -> Is Active)
field_label() {
    echo "$1" | tr '_' ' ' | awk '{
        out=""
        for(i=1;i<=length($0);i++){
            c=substr($0,i,1)
            if(c ~ /[A-Z]/ && i>1 && substr($0,i-1,1) !~ /[A-Z ]/) out=out" "c
            else out=out c
        }
        print toupper(substr(out,1,1)) substr(out,2)
    }'
}

# Display expression for a field in a list item (handles nullability + non-string)
field_display_expr() {
    local idx="$1"
    local name="${FIELD_NAMES[$idx]}"
    local type="${FIELD_TYPES[$idx]}"
    local nullable="${FIELD_NULLABLES[$idx]}"
    if [ "$type" = "String" ]; then
        if [ "$nullable" = "true" ]; then echo "item.${name} ?: \"\""; else echo "item.${name}"; fi
    else
        if [ "$nullable" = "true" ]; then echo "item.${name}?.toString() ?: \"\""; else echo "item.${name}.toString()"; fi
    fi
}

# Save-button enabled expression (first String field must be non-empty)
save_enabled_expr() {
    local model="$1"
    local fs_name="" fs_nullable="false"
    for i in "${!FIELD_TYPES[@]}"; do
        if [ "${FIELD_TYPES[$i]}" = "String" ]; then
            fs_name="${FIELD_NAMES[$i]}"
            fs_nullable="${FIELD_NULLABLES[$i]}"
            break
        fi
    done
    if [ -z "$fs_name" ]; then echo "!loading"; return; fi
    if [ "$fs_nullable" = "true" ]; then
        echo "!loading && !${model}.${fs_name}.isNullOrEmpty()"
    else
        echo "!loading && ${model}.${fs_name}.isNotEmpty()"
    fi
}

# Generate Compose form fields (one widget per business field)
generate_form_fields() {
    local model="$1"
    local result=""
    local first_done="false"
    for i in "${!FIELD_NAMES[@]}"; do
        local name="${FIELD_NAMES[$i]}"
        local type="${FIELD_TYPES[$i]}"
        local nullable="${FIELD_NULLABLES[$i]}"
        local label=$(field_label "$name")
        local focus=""
        if [ "$first_done" = "false" ] && [ "$type" != "Boolean" ]; then
            focus="\n                .focusRequester(focusRequester)"
            first_done="true"
        fi
        case "$type" in
            Boolean)
                result+="        Row(verticalAlignment = Alignment.CenterVertically) {\n"
                result+="            Switch(\n"
                result+="                checked = ${model}.${name},\n"
                result+="                onCheckedChange = { value -> onChange(${model}.copy(${name} = value)) }\n"
                result+="            )\n"
                result+="            Spacer(modifier = Modifier.width(16.dp))\n"
                result+="            Text(text = \"${label}\")\n"
                result+="        }\n"
                ;;
            String)
                local value_expr="${model}.${name}"
                [ "$nullable" = "true" ] && value_expr="${model}.${name} ?: \"\""
                result+="        OutlinedTextField(\n"
                result+="            modifier = Modifier.fillMaxWidth()${focus},\n"
                result+="            value = ${value_expr},\n"
                result+="            onValueChange = { onChange(${model}.copy(${name} = it)) },\n"
                result+="            label = { Text(\"${label}\") },\n"
                result+="            singleLine = true\n"
                result+="        )\n"
                ;;
            Int|Long)
                local conv="toIntOrNull" zero="0"
                [ "$type" = "Long" ] && conv="toLongOrNull" && zero="0L"
                local value_expr="${model}.${name}.toString()"
                local assign="it.${conv}() ?: ${zero}"
                if [ "$nullable" = "true" ]; then
                    value_expr="${model}.${name}?.toString() ?: \"\""
                    assign="it.${conv}()"
                fi
                result+="        OutlinedTextField(\n"
                result+="            modifier = Modifier.fillMaxWidth()${focus},\n"
                result+="            value = ${value_expr},\n"
                result+="            onValueChange = { onChange(${model}.copy(${name} = ${assign})) },\n"
                result+="            label = { Text(\"${label}\") },\n"
                result+="            singleLine = true,\n"
                result+="            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)\n"
                result+="        )\n"
                ;;
            Double)
                local value_expr="${model}.${name}.toString()"
                local assign="it.toDoubleOrNull() ?: 0.0"
                if [ "$nullable" = "true" ]; then
                    value_expr="${model}.${name}?.toString() ?: \"\""
                    assign="it.toDoubleOrNull()"
                fi
                result+="        OutlinedTextField(\n"
                result+="            modifier = Modifier.fillMaxWidth()${focus},\n"
                result+="            value = ${value_expr},\n"
                result+="            onValueChange = { onChange(${model}.copy(${name} = ${assign})) },\n"
                result+="            label = { Text(\"${label}\") },\n"
                result+="            singleLine = true,\n"
                result+="            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)\n"
                result+="        )\n"
                ;;
        esac
    done
    printf '%b' "$result"
}

# Create file with content
write_file() {
    local path="$1"
    local content="$2"
    mkdir -p "$(dirname "$path")"
    echo "$content" > "$path"
    echo "  Created: ${path#$PROJECT_ROOT/}"
}

# Update settings.gradle.kts
update_settings() {
    local type="$1"
    local name="$2"
    local settings_file="$PROJECT_ROOT/settings.gradle.kts"
    local include_stmt="include(\":$type:$name\")"

    if grep -q "$include_stmt" "$settings_file"; then
        echo "  settings.gradle.kts already includes $type:$name"
        return
    fi

    case "$type" in
        domain) marker="// Domain" ;;
        data) marker="// Data" ;;
        feature) marker="// Features" ;;
        *) return ;;
    esac

    if grep -q "$marker" "$settings_file"; then
        # Insert after the last include of this type
        sed -i '' "/$marker/,/^$/{
            /include(\":$type:/!b
            :a
            n
            /include(\":$type:/ba
            i\\
$include_stmt
        }" "$settings_file" 2>/dev/null || {
            # Fallback: append after marker section
            awk -v marker="$marker" -v stmt="$include_stmt" -v type="$type" '
            BEGIN { found=0; lastline=0 }
            { lines[NR]=$0 }
            $0 ~ marker { found=NR }
            found && /include\(":'"$type"':/ { lastline=NR }
            END {
                for(i=1; i<=NR; i++) {
                    print lines[i]
                    if(i==lastline) print stmt
                }
            }' "$settings_file" > "$settings_file.tmp" && mv "$settings_file.tmp" "$settings_file"
        }
    else
        echo "$include_stmt" >> "$settings_file"
    fi
    echo "  Updated settings.gradle.kts"
}

# Create feature module (full CRUD: list+paging+search+swipe-delete, create, edit, shared form)
create_feature_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')  # Remove hyphens for package
    local pascal_name=$(to_pascal_case "$name")
    local plural_pascal=$(pluralize "$pascal_name")
    local camel_name=$(to_camel_case "$name")
    local camel_plural=$(to_camel_plural "$name")
    local module_dir="$PROJECT_ROOT/feature/$module_name"

    if [ -d "$module_dir" ]; then
        echo -e "${RED}Error: Feature module '$module_name' already exists!${NC}"
        exit 1
    fi

    echo -e "\n${GREEN}Creating feature module: $module_name${NC}"

    # Reuse business fields if already collected (when invoked together with domain+data),
    # otherwise collect them now so the CRUD forms/list are field-aware.
    if [ ${#FIELD_NAMES[@]} -eq 0 ]; then
        collect_fields
    fi

    # Default model instance for Create/Edit initial state
    local default_args=""
    for i in "${!FIELD_NAMES[@]}"; do
        local fname="${FIELD_NAMES[$i]}"
        local ftype="${FIELD_TYPES[$i]}"
        local fnull="${FIELD_NULLABLES[$i]}"
        local fval
        if [ "$fnull" = "true" ]; then
            fval="null"
        else
            case "$ftype" in
                String) fval="\"\"" ;;
                Int|Long) fval="0" ;;
                Boolean) fval="true" ;;
                Double) fval="0.0" ;;
            esac
        fi
        default_args+="        ${fname} = ${fval},\\n"
    done
    local default_model=$(printf '%b' "$default_args")

    # First non-Boolean field drives the list item headline; second drives supporting text
    local headline_expr="\"\"" supporting_expr=""
    local hl_done="false"
    for i in "${!FIELD_NAMES[@]}"; do
        [ "${FIELD_TYPES[$i]}" = "Boolean" ] && continue
        if [ "$hl_done" = "false" ]; then
            headline_expr=$(field_display_expr "$i"); hl_done="true"
        elif [ -z "$supporting_expr" ]; then
            supporting_expr=$(field_display_expr "$i")
        fi
    done

    local form_fields=$(generate_form_fields "$camel_name")
    local save_enabled=$(save_enabled_expr "$camel_name")

    local src_path="$module_dir/src/commonMain/kotlin/mx/dobify/feature/$package_name"

    # build.gradle.kts
    write_file "$module_dir/build.gradle.kts" "plugins {
    id(\"kmp.feature\")
}

kotlin {
    sourceSets {
        val commonMain by getting {
            kotlin.srcDir(\"src/commonMain/kotlin\")
        }
        commonMain.dependencies {
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.paging.compose)
            implementation(project(\":core:common\"))
            implementation(project(\":core:network\"))
            implementation(project(\":domain:$module_name\"))
        }
    }
}

android {
    namespace = \"mx.dobify.feature.$package_name\"
}"

    # DI Module
    write_file "$src_path/di/${pascal_name}Module.kt" "package mx.dobify.feature.$package_name.di

import mx.dobify.feature.$package_name.presentation.Create${pascal_name}ViewModel
import mx.dobify.feature.$package_name.presentation.Edit${pascal_name}ViewModel
import mx.dobify.feature.$package_name.presentation.${pascal_name}ViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val ${camel_name}FeatureModule = module {
    viewModelOf(::${pascal_name}ViewModel)
    viewModelOf(::Create${pascal_name}ViewModel)
    viewModelOf(::Edit${pascal_name}ViewModel)
}"

    # List ViewModel (paging + debounced search + swipe-to-delete)
    write_file "$src_path/presentation/${pascal_name}ViewModel.kt" "package mx.dobify.feature.$package_name.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.usecase.Delete${pascal_name}UseCase
import mx.dobify.domain.$package_name.usecase.GetPaged${plural_pascal}UseCase
import kotlin.time.Duration.Companion.milliseconds

data class ${pascal_name}UiState(
    val searchQuery: String = \"\",
    val isLoading: Boolean = false,
    val error: String? = null,
)

class ${pascal_name}ViewModel(
    private val getPaged${plural_pascal}UseCase: GetPaged${plural_pascal}UseCase,
    private val delete${pascal_name}UseCase: Delete${pascal_name}UseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(${pascal_name}UiState())
    val uiState: StateFlow<${pascal_name}UiState> = _uiState.asStateFlow()

    private val refreshTrigger = MutableSharedFlow<Unit>(replay = 1)

    init {
        refreshTrigger.tryEmit(Unit)
    }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val ${camel_plural}PagingFlow: Flow<PagingData<$pascal_name>> =
        combine(
            _uiState.map { it.searchQuery }.debounce(300.milliseconds),
            refreshTrigger.onStart { emit(Unit) }
        ) { query, _ -> query }
            .flatMapLatest { query ->
                getPaged${plural_pascal}UseCase(query)
            }
            .cachedIn(viewModelScope)

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun delete(id: String) {
        viewModelScope.launch {
            delete${pascal_name}UseCase(id).collect { result ->
                when (result) {
                    is Result.Error -> {
                        _uiState.value =
                            _uiState.value.copy(error = result.exception.message, isLoading = false)
                    }

                    is Result.Loading -> {
                        _uiState.value = _uiState.value.copy(isLoading = true)
                    }

                    is Result.Success -> {
                        _uiState.value = _uiState.value.copy(error = null, isLoading = false)
                        refreshTrigger.emit(Unit)
                    }
                }
            }
        }
    }
}"

    # List Screen
    write_file "$src_path/presentation/${pascal_name}Screen.kt" "package mx.dobify.feature.$package_name.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import mx.dobify.core.ui.components.EmptySearchState
import mx.dobify.core.ui.components.FullScreenError
import mx.dobify.core.ui.components.PaginationErrorItem
import mx.dobify.core.ui.components.PaginationLoadingItem
import mx.dobify.core.ui.components.SearchBar
import mx.dobify.core.ui.components.SwipeToDeleteContainer
import mx.dobify.domain.$package_name.model.$pascal_name
import org.koin.compose.koinInject

@Composable
fun ${pascal_name}Screen(
    modifier: Modifier = Modifier,
    viewModel: ${pascal_name}ViewModel = koinInject(),
    on${pascal_name}Click: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val lazyPagingItems = viewModel.${camel_plural}PagingFlow.collectAsLazyPagingItems()

    ${pascal_name}Content(
        modifier = modifier,
        uiState = uiState,
        lazyPagingItems = lazyPagingItems,
        onSearchQueryChanged = viewModel::updateSearchQuery,
        onDelete = viewModel::delete,
        on${pascal_name}Click = on${pascal_name}Click
    )
}

@Composable
private fun ${pascal_name}Content(
    modifier: Modifier = Modifier,
    uiState: ${pascal_name}UiState,
    lazyPagingItems: LazyPagingItems<$pascal_name>,
    onSearchQueryChanged: (String) -> Unit,
    onDelete: (String) -> Unit,
    on${pascal_name}Click: (String) -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxSize()
    ) {
        SearchBar(
            query = uiState.searchQuery,
            onQueryChanged = onSearchQueryChanged,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 0.dp),
            onSearch = {}
        )
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),

                ) {
                items(
                    count = lazyPagingItems.itemCount,
                    key = lazyPagingItems.itemKey { it.id }
                ) { index ->
                    val item = lazyPagingItems[index]
                    if (item != null) {
                        SwipeToDeleteContainer(onDelete = { onDelete(item.id) }) {
                            ${pascal_name}Item(
                                item = item,
                                onClick = on${pascal_name}Click
                            )
                        }
                    }
                }
            }
            lazyPagingItems.apply {
                when (val appendState = loadState.append) {
                    is LoadState.Loading -> {
                        PaginationLoadingItem()
                    }

                    is LoadState.Error -> {
                        PaginationErrorItem(
                            errorMessage = appendState.error.toString(),
                            onRetry = { retry() }
                        )
                    }

                    else -> Unit
                }
            }
            lazyPagingItems.apply {
                when (loadState.refresh) {
                    is LoadState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }

                    is LoadState.Error -> {
                        val errorState = loadState.refresh as LoadState.Error
                        FullScreenError(
                            message = errorState.error.toString(),
                            onRetry = { refresh() },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    is LoadState.NotLoading if itemCount == 0 -> {
                        EmptySearchState(
                            text = \"No ${camel_plural} found\",
                            retry = {
                                refresh()
                            }
                        )
                    }

                    else -> Unit
                }
            }

        }
    }
}

@Composable
private fun ${pascal_name}Item(
    item: $pascal_name,
    onClick: (id: String) -> Unit = {},
) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(item.id) },
        headlineContent = {
            Text(
                text = ${headline_expr},
                style = MaterialTheme.typography.titleMedium
            )
        },$([ -n "$supporting_expr" ] && printf '\n        supportingContent = {\n            Text(\n                text = %s,\n                style = MaterialTheme.typography.bodyMedium\n            )\n        },' "$supporting_expr")
    )
}"

    # Shared Form
    write_file "$src_path/presentation/${pascal_name}Form.kt" "package mx.dobify.feature.$package_name.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mx.dobify.domain.$package_name.model.$pascal_name

@Composable
fun ${pascal_name}Form(
    $camel_name: $pascal_name,
    onSave: ($pascal_name) -> Unit,
    onChange: ($pascal_name) -> Unit = {},
    loading: Boolean = false
) {
    val scrollState = rememberScrollState()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    Column(
        modifier = Modifier.imePadding()
            .verticalScroll(scrollState)
    ) {
${form_fields}
        Button(
            enabled = ${save_enabled},
            modifier = Modifier.fillMaxWidth(),
            onClick = { onSave($camel_name) },
            content = {
                Text(\"Save\")
            }
        )
    }
}

@Preview
@Composable
private fun ${pascal_name}FormPreview() {
    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            ${pascal_name}Form(
                $camel_name = $pascal_name(
                    id = \"1\",
${default_model}
                ),
                onSave = {}
            )
        }
    }
}"

    # Create ViewModel
    write_file "$src_path/presentation/Create${pascal_name}ViewModel.kt" "package mx.dobify.feature.$package_name.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.usecase.Create${pascal_name}UseCase

data class Create${pascal_name}UiState(
    val $camel_name: $pascal_name = $pascal_name(
        id = \"\",
${default_model}
    ),
    val isLoading: Boolean = false,
    val error: String? = null,
    val saveSuccess: Boolean = false
)

class Create${pascal_name}ViewModel(
    private val create${pascal_name}UseCase: Create${pascal_name}UseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(Create${pascal_name}UiState())
    val uiState: StateFlow<Create${pascal_name}UiState> = _uiState.asStateFlow()

    fun onStateChange($camel_name: $pascal_name) {
        _uiState.value = _uiState.value.copy($camel_name = $camel_name)
    }

    fun save($camel_name: $pascal_name) {
        viewModelScope.launch {
            create${pascal_name}UseCase($camel_name).collect { result ->
                when (result) {
                    is Result.Loading -> _uiState.value =
                        _uiState.value.copy(isLoading = true, error = null)

                    is Result.Success -> _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = null,
                            $camel_name = result.data,
                            saveSuccess = true
                        )

                    is Result.Error -> _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = result.exception.message ?: \"Failed to create $camel_name\"
                        )
                }
            }
        }
    }
}"

    # Create Screen
    write_file "$src_path/presentation/Create${pascal_name}Screen.kt" "package mx.dobify.feature.$package_name.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mx.dobify.domain.$package_name.model.$pascal_name
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun Create${pascal_name}Screen(
    viewModel: Create${pascal_name}ViewModel = koinViewModel(),
    onNavigateBack: () -> Unit = { },
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            snackbarHostState.showSnackbar(
                message = error,
                duration = SnackbarDuration.Short
            )
        }
    }
    Create${pascal_name}Content(
        $camel_name = uiState.$camel_name,
        onChange = viewModel::onStateChange,
        onSave = viewModel::save,
        loading = uiState.isLoading,
    )
}

@Composable
private fun Create${pascal_name}Content(
    $camel_name: $pascal_name,
    onChange: ($pascal_name) -> Unit = { },
    onSave: ($pascal_name) -> Unit = { },
    loading: Boolean = false
) {
    Box(
        modifier = Modifier.fillMaxSize()
            .padding(16.dp)
    ) {
        ${pascal_name}Form(
            $camel_name = $camel_name,
            onSave = onSave,
            onChange = onChange,
            loading = loading
        )
    }
}"

    # Edit ViewModel
    write_file "$src_path/presentation/Edit${pascal_name}ViewModel.kt" "package mx.dobify.feature.$package_name.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.usecase.Get${pascal_name}UseCase
import mx.dobify.domain.$package_name.usecase.Update${pascal_name}UseCase

data class Edit${pascal_name}UiState(
    val $camel_name: $pascal_name = $pascal_name(
        id = \"\",
${default_model}
    ),
    val isLoading: Boolean = false,
    val error: String? = null,
    val saveSuccess: Boolean = false,
)

class Edit${pascal_name}ViewModel(
    private val get${pascal_name}UseCase: Get${pascal_name}UseCase,
    private val update${pascal_name}UseCase: Update${pascal_name}UseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(Edit${pascal_name}UiState())
    val uiState: StateFlow<Edit${pascal_name}UiState> = _uiState.asStateFlow()

    fun load(id: String) {
        if (id.isEmpty()) return
        viewModelScope.launch {
            get${pascal_name}UseCase(id).collect { result ->
                when (result) {
                    is Result.Loading -> _uiState.value =
                        _uiState.value.copy(isLoading = true, error = null)

                    is Result.Success -> _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = null,
                            $camel_name = result.data
                        )

                    is Result.Error -> _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = result.exception.message ?: \"Failed to load $camel_name\"
                        )
                }
            }
        }
    }

    fun onStateChange($camel_name: $pascal_name) {
        _uiState.value = _uiState.value.copy($camel_name = $camel_name)
    }

    fun save($camel_name: $pascal_name) {
        viewModelScope.launch {
            update${pascal_name}UseCase($camel_name).collect { result ->
                when (result) {
                    is Result.Loading -> _uiState.value =
                        _uiState.value.copy(isLoading = true, error = null)

                    is Result.Success -> _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = null,
                            $camel_name = result.data,
                            saveSuccess = true
                        )

                    is Result.Error -> _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = result.exception.message ?: \"Failed to save $camel_name\"
                        )
                }
            }
        }
    }
}"

    # Edit Screen
    write_file "$src_path/presentation/Edit${pascal_name}Screen.kt" "package mx.dobify.feature.$package_name.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mx.dobify.domain.$package_name.model.$pascal_name
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun Edit${pascal_name}Screen(
    id: String,
    viewModel: Edit${pascal_name}ViewModel = koinViewModel(),
    onNavigateBack: () -> Unit = { }
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(id) {
        viewModel.load(id)
    }

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            onNavigateBack()
        }
    }

    Edit${pascal_name}Content(
        $camel_name = uiState.$camel_name,
        loading = uiState.isLoading,
        onChange = viewModel::onStateChange,
        onSave = viewModel::save
    )
}

@Composable
private fun Edit${pascal_name}Content(
    $camel_name: $pascal_name,
    loading: Boolean,
    onChange: ($pascal_name) -> Unit,
    onSave: ($pascal_name) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize()
            .padding(16.dp)
    ) {
        ${pascal_name}Form(
            $camel_name = $camel_name,
            onSave = onSave,
            onChange = onChange,
            loading = loading
        )
    }
}"

    update_settings "feature" "$module_name"
    add_feature_to_compose_app_gradle "$name"
    add_feature_to_app_module "$name"

    echo -e "\n${GREEN}✓ Feature module '$module_name' created with CRUD scaffolding!${NC}"
}

# Create SQLDelight .sq file
create_sq_file() {
    local name="$1"
    local pascal_name=$(to_pascal_case "$name")
    local plural_pascal=$(pluralize "$pascal_name")
    local camel_name=$(to_camel_case "$name")
    local sq_dir="$PROJECT_ROOT/core/database/src/commonMain/sqldelight/mx/dobify/database"
    local sq_file="$sq_dir/${pascal_name}.sq"

    if [ -f "$sq_file" ]; then
        echo -e "${YELLOW}  SQLDelight file '${pascal_name}.sq' already exists, skipping...${NC}"
        return
    fi

    # Generate field-specific SQL parts
    local sql_fields=$(generate_sql_fields)
    local insert_cols=$(generate_sql_insert_cols)
    local insert_placeholders=$(generate_sql_insert_placeholders)
    local update_set=$(generate_sql_update_set)

    # Determine search field (use first String field, fallback to first field)
    local search_field="${FIELD_SNAKE_CASES[0]}"
    for i in "${!FIELD_TYPES[@]}"; do
        if [ "${FIELD_TYPES[$i]}" = "String" ]; then
            search_field="${FIELD_SNAKE_CASES[$i]}"
            break
        fi
    done

    write_file "$sq_file" "CREATE TABLE ${pascal_name}Entity (
    -- Primary key
    id TEXT NOT NULL PRIMARY KEY,
    -- Business fields
${sql_fields}
    -- Sync fields
    sync_status TEXT NOT NULL,
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_sync_attempt_at INTEGER,
    -- Timestamps
    created_at TEXT,
    updated_at TEXT,
    deleted_at TEXT
);

-- Read operations
getAll${plural_pascal}:
SELECT * FROM ${pascal_name}Entity
WHERE sync_status != 'PENDING_DELETE';

get${plural_pascal}Paged:
SELECT * FROM ${pascal_name}Entity
WHERE (:search IS NULL OR ${search_field} LIKE '%' || :search || '%')
AND sync_status != 'PENDING_DELETE'
ORDER BY ${search_field} ASC
LIMIT :limit OFFSET :offset;

count${plural_pascal}:
SELECT COUNT(*) FROM ${pascal_name}Entity
WHERE (:search IS NULL OR ${search_field} LIKE '%' || :search || '%')
AND sync_status != 'PENDING_DELETE';

get${pascal_name}ById:
SELECT * FROM ${pascal_name}Entity WHERE id = ?;

-- Write operations
insert${pascal_name}:
INSERT OR REPLACE INTO ${pascal_name}Entity (
    id, ${insert_cols}, sync_status, retry_count, last_sync_attempt_at, created_at, updated_at, deleted_at
)
VALUES (?, ${insert_placeholders}, ?, ?, ?, ?, ?, ?);

-- Update operation
update${pascal_name}:
UPDATE ${pascal_name}Entity SET
${update_set}
    sync_status = ?,
    retry_count = ?,
    last_sync_attempt_at = ?,
    updated_at = ?,
    deleted_at = ?
WHERE id = ?;

-- Delete operations
delete${pascal_name}ById:
DELETE FROM ${pascal_name}Entity WHERE id = ?;

deleteAll${plural_pascal}:
DELETE FROM ${pascal_name}Entity;

-- Sync helpers
getPending${plural_pascal}:
SELECT * FROM ${pascal_name}Entity WHERE sync_status != 'SYNCED';

getLastSyncTimestamp:
SELECT MAX(last_sync_attempt_at) FROM ${pascal_name}Entity WHERE sync_status = 'SYNCED';"

    echo "  Created SQLDelight file: ${pascal_name}.sq"
}

# Create DAO file
create_dao_file() {
    local name="$1"
    local pascal_name=$(to_pascal_case "$name")
    local plural_pascal=$(pluralize "$pascal_name")
    local camel_name=$(to_camel_case "$name")
    local dao_dir="$PROJECT_ROOT/core/database/src/commonMain/kotlin/dao"
    local dao_file="$dao_dir/${pascal_name}Dao.kt"

    if [ -f "$dao_file" ]; then
        echo -e "${YELLOW}  DAO '${pascal_name}Dao.kt' already exists, skipping...${NC}"
        return
    fi

    # Generate field-specific DAO params
    local dao_insert_params=$(generate_dao_insert_params)
    local dao_update_params=$(generate_dao_update_params)

    write_file "$dao_file" "package mx.dobify.core.database.dao

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import mx.dobify.core.database.AppDatabase
import mx.dobify.database.${pascal_name}Entity

class ${pascal_name}Dao(
    private val database: AppDatabase
) {
    fun getAll(): Flow<List<${pascal_name}Entity>> = database
        .${camel_name}Queries
        .getAll${plural_pascal}()
        .asFlow()
        .mapToList(Dispatchers.Default)

    fun getPaged(
        search: String?,
        limit: Long,
        offset: Long
    ): List<${pascal_name}Entity> = database
        .${camel_name}Queries
        .get${plural_pascal}Paged(search, limit, offset)
        .executeAsList()

    fun count(search: String?): Long = database
        .${camel_name}Queries
        .count${plural_pascal}(search)
        .executeAsOne()

    fun getById(id: String): ${pascal_name}Entity? = database
        .${camel_name}Queries
        .get${pascal_name}ById(id)
        .executeAsOneOrNull()

    fun insert(entity: ${pascal_name}Entity) {
        database.${camel_name}Queries.insert${pascal_name}(
            id = entity.id,
${dao_insert_params}
            sync_status = entity.sync_status,
            retry_count = entity.retry_count,
            last_sync_attempt_at = entity.last_sync_attempt_at,
            created_at = entity.created_at,
            updated_at = entity.updated_at,
            deleted_at = entity.deleted_at
        )
    }

    suspend fun insertBatch(entities: List<${pascal_name}Entity>) {
        database.${camel_name}Queries.transaction {
            entities.forEach { entity ->
                database.${camel_name}Queries.insert${pascal_name}(
                    id = entity.id,
${dao_insert_params}
                    sync_status = entity.sync_status,
                    retry_count = entity.retry_count,
                    last_sync_attempt_at = entity.last_sync_attempt_at,
                    created_at = entity.created_at,
                    updated_at = entity.updated_at,
                    deleted_at = entity.deleted_at
                )
            }
        }
    }

    fun update(entity: ${pascal_name}Entity) {
        database.${camel_name}Queries.update${pascal_name}(
${dao_update_params}
            sync_status = entity.sync_status,
            retry_count = entity.retry_count,
            last_sync_attempt_at = entity.last_sync_attempt_at,
            updated_at = entity.updated_at,
            deleted_at = entity.deleted_at,
            id = entity.id
        )
    }

    fun deleteById(id: String) {
        database.${camel_name}Queries.delete${pascal_name}ById(id)
    }

    fun deleteAll() {
        database.${camel_name}Queries.deleteAll${plural_pascal}()
    }

    fun getPending(): List<${pascal_name}Entity> = database
        .${camel_name}Queries
        .getPending${plural_pascal}()
        .executeAsList()

    fun getLastSyncTimestamp(): Long? = database
        .${camel_name}Queries
        .getLastSyncTimestamp()
        .executeAsOneOrNull()
        ?.MAX
}"

    echo "  Created DAO: ${pascal_name}Dao.kt"
}

# Add DAO to DatabaseModule.kt
add_dao_to_database_module() {
    local name="$1"
    local pascal_name=$(to_pascal_case "$name")
    local db_module="$PROJECT_ROOT/core/database/src/commonMain/kotlin/di/DatabaseModule.kt"

    if [ ! -f "$db_module" ]; then
        echo -e "${YELLOW}  DatabaseModule.kt not found, skipping DAO registration...${NC}"
        return
    fi

    # Check if already registered
    if grep -q "import.*\.${pascal_name}Dao$" "$db_module"; then
        echo -e "${YELLOW}  ${pascal_name}Dao already in DatabaseModule.kt, skipping...${NC}"
        return
    fi

    local import_line="import mx.dobify.core.database.dao.${pascal_name}Dao"
    local singleton_line="    single { ${pascal_name}Dao(get()) }"

    # Use awk: add import after last Dao import, add singleton after last Dao singleton
    awk -v imp="$import_line" -v sing="$singleton_line" '
    {
        lines[NR] = $0
        if ($0 ~ /import.*\..*Dao$/) last_import = NR
        if ($0 ~ /single \{ .*Dao\(get\(\)\) \}/) last_singleton = NR
    }
    END {
        for (i = 1; i <= NR; i++) {
            print lines[i]
            if (i == last_import) print imp
            if (i == last_singleton) print sing
        }
    }' "$db_module" > "$db_module.tmp" && mv "$db_module.tmp" "$db_module"

    echo "  Registered ${pascal_name}Dao in DatabaseModule.kt"
}

# Add domain/data modules to AppModule.kt
add_modules_to_app_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')
    local pascal_name=$(to_pascal_case "$name")
    local camel_name=$(to_camel_case "$name")
    local app_module="$PROJECT_ROOT/composeApp/src/commonMain/kotlin/di/AppModule.kt"

    if [ ! -f "$app_module" ]; then
        echo -e "${YELLOW}  AppModule.kt not found, skipping module registration...${NC}"
        return
    fi

    # Check if already registered
    if grep -q "import.*\.${camel_name}Module$" "$app_module"; then
        echo -e "${YELLOW}  ${camel_name}Module already in AppModule.kt, skipping...${NC}"
        return
    fi

    local domain_import="import mx.dobify.domain.${package_name}.di.${camel_name}Module"
    local data_import="import mx.dobify.data.${package_name}.di.${camel_name}DataModule"

    # Use awk: add imports after last data/domain imports, add modules before closing )
    # Also ensure previous module line ends with comma
    awk -v dom_imp="$domain_import" -v dat_imp="$data_import" \
        -v dom_mod="        ${camel_name}Module," -v dat_mod="        ${camel_name}DataModule," '
    {
        lines[NR] = $0
        if ($0 ~ /import mx\.dobify\.domain\./) last_domain_import = NR
        if ($0 ~ /import mx\.dobify\.data\./) last_data_import = NR
        if ($0 ~ /^    \)$/) closing_paren = NR
    }
    END {
        for (i = 1; i <= NR; i++) {
            line = lines[i]
            # Add comma to line before closing paren if missing
            if (i == closing_paren - 1 && line !~ /,$/) {
                sub(/$/, ",", line)
            }
            print line
            if (i == last_domain_import) print dom_imp
            if (i == last_data_import) print dat_imp
            if (i == closing_paren - 1) {
                print dom_mod
                print dat_mod
            }
        }
    }' "$app_module" > "$app_module.tmp" && mv "$app_module.tmp" "$app_module"

    echo "  Registered ${camel_name}Module and ${camel_name}DataModule in AppModule.kt"
}

# Remove domain/data modules from AppModule.kt
remove_modules_from_app_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')
    local camel_name=$(to_camel_case "$name")
    local app_module="$PROJECT_ROOT/composeApp/src/commonMain/kotlin/di/AppModule.kt"

    if [ ! -f "$app_module" ]; then
        echo -e "${YELLOW}  AppModule.kt not found, skipping...${NC}"
        return
    fi

    local modified=false

    # Remove imports
    if grep -q "import.*${camel_name}Module" "$app_module"; then
        sed -i '' "/import.*\.${camel_name}Module$/d" "$app_module"
        modified=true
    fi
    if grep -q "import.*${camel_name}DataModule" "$app_module"; then
        sed -i '' "/import.*\.${camel_name}DataModule$/d" "$app_module"
        modified=true
    fi

    # Remove from includes()
    if grep -q "${camel_name}Module," "$app_module"; then
        sed -i '' "/${camel_name}Module,/d" "$app_module"
        modified=true
    fi
    if grep -q "${camel_name}DataModule," "$app_module"; then
        sed -i '' "/${camel_name}DataModule,/d" "$app_module"
        modified=true
    fi

    if [ "$modified" = true ]; then
        echo "  Removed ${camel_name}Module and ${camel_name}DataModule from AppModule.kt"
    else
        echo -e "${YELLOW}  Modules not found in AppModule.kt, skipping...${NC}"
    fi
}

# Add repository touch to initializeSync() in MyApp.kt and MainViewController.kt
add_repo_touch_to_init_sync() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')
    local pascal_name=$(to_pascal_case "$name")

    local touch_line="    getKoin().get<mx.dobify.domain.${package_name}.repository.${pascal_name}Repository>()"

    # Android: MyApp.kt
    local android_file="$PROJECT_ROOT/composeApp/src/androidMain/kotlin/MyApp.kt"
    if [ -f "$android_file" ]; then
        if grep -q "mx.dobify.domain.${package_name}.repository.${pascal_name}Repository" "$android_file"; then
            echo -e "${YELLOW}  ${pascal_name}Repository already in MyApp.kt initializeSync, skipping...${NC}"
        else
            # Insert after last getKoin().get<...Repository>() line in initializeSync (not other functions)
            awk -v touch="$touch_line" '
            {
                lines[NR] = $0
                if ($0 ~ /private fun initializeSync\(\)/) in_sync = 1
                if (in_sync && $0 ~ /^[[:space:]]*\}[[:space:]]*$/) in_sync = 0
                if (in_sync && $0 ~ /getKoin\(\)\.get<.*Repository>/) last_touch = NR
            }
            END {
                for (i = 1; i <= NR; i++) {
                    print lines[i]
                    if (i == last_touch) print touch
                }
            }' "$android_file" > "$android_file.tmp" && mv "$android_file.tmp" "$android_file"
            echo "  Added ${pascal_name}Repository touch to MyApp.kt"
        fi
    fi

    # iOS: MainViewController.kt
    local ios_file="$PROJECT_ROOT/composeApp/src/iosMain/kotlin/mx/dobify/pos/MainViewController.kt"
    if [ -f "$ios_file" ]; then
        if grep -q "mx.dobify.domain.${package_name}.repository.${pascal_name}Repository" "$ios_file"; then
            echo -e "${YELLOW}  ${pascal_name}Repository already in MainViewController.kt initializeSync, skipping...${NC}"
        else
            awk -v touch="$touch_line" '
            {
                lines[NR] = $0
                if ($0 ~ /private fun initializeSync\(\)/) in_sync = 1
                if (in_sync && $0 ~ /^[[:space:]]*\}[[:space:]]*$/) in_sync = 0
                if (in_sync && $0 ~ /getKoin\(\)\.get<.*Repository>/) last_touch = NR
            }
            END {
                for (i = 1; i <= NR; i++) {
                    print lines[i]
                    if (i == last_touch) print touch
                }
            }' "$ios_file" > "$ios_file.tmp" && mv "$ios_file.tmp" "$ios_file"
            echo "  Added ${pascal_name}Repository touch to MainViewController.kt"
        fi
    fi
}

# Remove repository touch from initializeSync() in MyApp.kt and MainViewController.kt
remove_repo_touch_from_init_sync() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')
    local pascal_name=$(to_pascal_case "$name")

    local pattern="mx.dobify.domain.${package_name}.repository.${pascal_name}Repository"

    # Android: MyApp.kt
    local android_file="$PROJECT_ROOT/composeApp/src/androidMain/kotlin/MyApp.kt"
    if [ -f "$android_file" ] && grep -q "$pattern" "$android_file"; then
        sed -i '' "/$pattern/d" "$android_file"
        echo "  Removed ${pascal_name}Repository touch from MyApp.kt"
    fi

    # iOS: MainViewController.kt
    local ios_file="$PROJECT_ROOT/composeApp/src/iosMain/kotlin/mx/dobify/pos/MainViewController.kt"
    if [ -f "$ios_file" ] && grep -q "$pattern" "$ios_file"; then
        sed -i '' "/$pattern/d" "$ios_file"
        echo "  Removed ${pascal_name}Repository touch from MainViewController.kt"
    fi
}

# Add domain/data project dependencies to composeApp/build.gradle.kts
add_deps_to_compose_app_gradle() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local gradle_file="$PROJECT_ROOT/composeApp/build.gradle.kts"

    if [ ! -f "$gradle_file" ]; then
        echo -e "${YELLOW}  composeApp/build.gradle.kts not found, skipping...${NC}"
        return
    fi

    # Check if already added
    if grep -q "project(\":domain:$module_name\")" "$gradle_file"; then
        echo -e "${YELLOW}  Domain/data deps already in composeApp/build.gradle.kts, skipping...${NC}"
        return
    fi

    local domain_dep="            implementation(project(\":domain:$module_name\"))"
    local data_dep="            implementation(project(\":data:$module_name\"))"

    # Use awk: add domain dep after last domain project, add data dep after last data project
    awk -v dom_dep="$domain_dep" -v dat_dep="$data_dep" '
    {
        lines[NR] = $0
        if ($0 ~ /implementation\(project\(":domain:/) last_domain = NR
        if ($0 ~ /implementation\(project\(":data:/) last_data = NR
    }
    END {
        for (i = 1; i <= NR; i++) {
            print lines[i]
            if (i == last_domain) print dom_dep
            if (i == last_data) print dat_dep
        }
    }' "$gradle_file" > "$gradle_file.tmp" && mv "$gradle_file.tmp" "$gradle_file"

    echo "  Added domain:$module_name and data:$module_name to composeApp/build.gradle.kts"
}

# Remove domain/data project dependencies from composeApp/build.gradle.kts
remove_deps_from_compose_app_gradle() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local gradle_file="$PROJECT_ROOT/composeApp/build.gradle.kts"

    if [ ! -f "$gradle_file" ]; then
        echo -e "${YELLOW}  composeApp/build.gradle.kts not found, skipping...${NC}"
        return
    fi

    local modified=false

    if grep -q "project(\":domain:$module_name\")" "$gradle_file"; then
        sed -i '' "/project(\":domain:$module_name\")/d" "$gradle_file"
        modified=true
    fi

    if grep -q "project(\":data:$module_name\")" "$gradle_file"; then
        sed -i '' "/project(\":data:$module_name\")/d" "$gradle_file"
        modified=true
    fi

    if [ "$modified" = true ]; then
        echo "  Removed domain:$module_name and data:$module_name from composeApp/build.gradle.kts"
    else
        echo -e "${YELLOW}  Deps not found in composeApp/build.gradle.kts, skipping...${NC}"
    fi
}

# Add feature module to AppModule.kt
add_feature_to_app_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')
    local camel_name=$(to_camel_case "$name")
    local app_module="$PROJECT_ROOT/composeApp/src/commonMain/kotlin/di/AppModule.kt"

    if [ ! -f "$app_module" ]; then
        echo -e "${YELLOW}  AppModule.kt not found, skipping feature module registration...${NC}"
        return
    fi

    # Check if already registered
    if grep -q "import.*\.${camel_name}FeatureModule$" "$app_module"; then
        echo -e "${YELLOW}  ${camel_name}FeatureModule already in AppModule.kt, skipping...${NC}"
        return
    fi

    local feature_import="import mx.dobify.feature.${package_name}.di.${camel_name}FeatureModule"

    # Use awk: add import after last feature import, add module before closing )
    awk -v feat_imp="$feature_import" -v feat_mod="        ${camel_name}FeatureModule," '
    {
        lines[NR] = $0
        if ($0 ~ /import mx\.dobify\.feature\./) last_feature_import = NR
        if ($0 ~ /^    \)$/) closing_paren = NR
    }
    END {
        for (i = 1; i <= NR; i++) {
            line = lines[i]
            # Add comma to line before closing paren if missing
            if (i == closing_paren - 1 && line !~ /,$/) {
                sub(/$/, ",", line)
            }
            print line
            if (i == last_feature_import) print feat_imp
            if (i == closing_paren - 1) {
                print feat_mod
            }
        }
    }' "$app_module" > "$app_module.tmp" && mv "$app_module.tmp" "$app_module"

    echo "  Registered ${camel_name}FeatureModule in AppModule.kt"
}

# Remove feature module from AppModule.kt
remove_feature_from_app_module() {
    local name="$1"
    local camel_name=$(to_camel_case "$name")
    local app_module="$PROJECT_ROOT/composeApp/src/commonMain/kotlin/di/AppModule.kt"

    if [ ! -f "$app_module" ]; then
        echo -e "${YELLOW}  AppModule.kt not found, skipping...${NC}"
        return
    fi

    local modified=false

    # Remove import
    if grep -q "import.*${camel_name}FeatureModule" "$app_module"; then
        sed -i '' "/import.*\.${camel_name}FeatureModule$/d" "$app_module"
        modified=true
    fi

    # Remove from includes()
    if grep -q "${camel_name}FeatureModule," "$app_module"; then
        sed -i '' "/${camel_name}FeatureModule,/d" "$app_module"
        modified=true
    fi

    if [ "$modified" = true ]; then
        echo "  Removed ${camel_name}FeatureModule from AppModule.kt"
    else
        echo -e "${YELLOW}  Feature module not found in AppModule.kt, skipping...${NC}"
    fi
}

# Add feature project dependency to composeApp/build.gradle.kts
add_feature_to_compose_app_gradle() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local gradle_file="$PROJECT_ROOT/composeApp/build.gradle.kts"

    if [ ! -f "$gradle_file" ]; then
        echo -e "${YELLOW}  composeApp/build.gradle.kts not found, skipping...${NC}"
        return
    fi

    # Check if already added
    if grep -q "project(\":feature:$module_name\")" "$gradle_file"; then
        echo -e "${YELLOW}  Feature dep already in composeApp/build.gradle.kts, skipping...${NC}"
        return
    fi

    local feature_dep="            implementation(project(\":feature:$module_name\"))"

    # Use awk: add feature dep after last feature project (excluding api() lines)
    awk -v feat_dep="$feature_dep" '
    {
        lines[NR] = $0
        if ($0 ~ /implementation\(project\(":feature:/) last_feature = NR
    }
    END {
        for (i = 1; i <= NR; i++) {
            print lines[i]
            if (i == last_feature) print feat_dep
        }
    }' "$gradle_file" > "$gradle_file.tmp" && mv "$gradle_file.tmp" "$gradle_file"

    echo "  Added feature:$module_name to composeApp/build.gradle.kts"
}

# Remove feature project dependency from composeApp/build.gradle.kts
remove_feature_from_compose_app_gradle() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local gradle_file="$PROJECT_ROOT/composeApp/build.gradle.kts"

    if [ ! -f "$gradle_file" ]; then
        echo -e "${YELLOW}  composeApp/build.gradle.kts not found, skipping...${NC}"
        return
    fi

    if grep -q "project(\":feature:$module_name\")" "$gradle_file"; then
        sed -i '' "/project(\":feature:$module_name\")/d" "$gradle_file"
        echo "  Removed feature:$module_name from composeApp/build.gradle.kts"
    else
        echo -e "${YELLOW}  Feature dep not found in composeApp/build.gradle.kts, skipping...${NC}"
    fi
}

# Create domain module
create_domain_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')  # Remove hyphens for package
    local pascal_name=$(to_pascal_case "$name")
    local plural_pascal=$(pluralize "$pascal_name")
    local camel_name=$(to_camel_case "$name")
    local module_dir="$PROJECT_ROOT/domain/$module_name"

    if [ -d "$module_dir" ]; then
        echo -e "${YELLOW}  Domain module '$module_name' already exists, skipping...${NC}"
        return
    fi

    local src_path="$module_dir/src/commonMain/kotlin/mx/dobify/domain/$package_name"

    # build.gradle.kts
    write_file "$module_dir/build.gradle.kts" "plugins {
    id(\"kmp.library\")
}

android {
    namespace = \"mx.dobify.domain.$package_name\"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.coroutines.core)
            implementation(libs.koin.core)
            implementation(libs.androidx.paging.common)
            implementation(project(\":core:common\"))
        }
    }
}"

    # Generate domain fields
    local domain_fields=$(generate_domain_fields)

    # Model
    write_file "$src_path/model/${pascal_name}.kt" "package mx.dobify.domain.$package_name.model

data class $pascal_name(
    val id: String,
${domain_fields}
    val syncStatus: String = \"SYNCED\",
    val retryCount: Int = 0,
    val lastSyncAttemptAt: Long? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val deletedAt: String? = null
)"

    # Repository Interface
    write_file "$src_path/repository/${pascal_name}Repository.kt" "package mx.dobify.domain.$package_name.repository

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import mx.dobify.core.common.Result
import mx.dobify.core.common.util.PaginatedResponse
import mx.dobify.domain.$package_name.model.$pascal_name

interface ${pascal_name}Repository {
    // Read operations
    fun getAll(): Flow<Result<List<$pascal_name>>>
    fun get${plural_pascal}Paged(search: String? = null): Flow<PagingData<$pascal_name>>
    fun get${plural_pascal}(page: Int, search: String? = null): Flow<Result<PaginatedResponse<$pascal_name>>>
    fun get${pascal_name}(id: String): Flow<Result<$pascal_name>>

    // Write operations
    fun create${pascal_name}($camel_name: $pascal_name): Flow<Result<$pascal_name>>
    fun update${pascal_name}($camel_name: $pascal_name): Flow<Result<$pascal_name>>
    fun delete${pascal_name}(id: String): Flow<Result<Unit>>

    // Sync operations
    suspend fun sync${plural_pascal}(): Result<Unit>
}"

    # Get UseCase
    write_file "$src_path/usecase/Get${pascal_name}UseCase.kt" "package mx.dobify.domain.$package_name.usecase

import kotlinx.coroutines.flow.Flow
import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class Get${pascal_name}UseCase(
    private val repository: ${pascal_name}Repository
) {
    operator fun invoke(id: String): Flow<Result<$pascal_name>> =
        repository.get${pascal_name}(id)
}"

    # GetList UseCase
    write_file "$src_path/usecase/Get${plural_pascal}UseCase.kt" "package mx.dobify.domain.$package_name.usecase

import kotlinx.coroutines.flow.Flow
import mx.dobify.core.common.Result
import mx.dobify.core.common.util.PaginatedResponse
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class Get${plural_pascal}UseCase(
    private val repository: ${pascal_name}Repository
) {
    operator fun invoke(
        page: Int = 1,
        search: String? = null
    ): Flow<Result<PaginatedResponse<$pascal_name>>> = repository.get${plural_pascal}(page, search)
}"

    # GetPaged UseCase
    write_file "$src_path/usecase/GetPaged${plural_pascal}UseCase.kt" "package mx.dobify.domain.$package_name.usecase

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class GetPaged${plural_pascal}UseCase(
    private val repository: ${pascal_name}Repository
) {
    operator fun invoke(search: String? = null): Flow<PagingData<$pascal_name>> =
        repository.get${plural_pascal}Paged(search)
}"

    # Create UseCase
    write_file "$src_path/usecase/Create${pascal_name}UseCase.kt" "package mx.dobify.domain.$package_name.usecase

import kotlinx.coroutines.flow.Flow
import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class Create${pascal_name}UseCase(
    private val repository: ${pascal_name}Repository
) {
    operator fun invoke($camel_name: $pascal_name): Flow<Result<$pascal_name>> =
        repository.create${pascal_name}($camel_name)
}"

    # Update UseCase
    write_file "$src_path/usecase/Update${pascal_name}UseCase.kt" "package mx.dobify.domain.$package_name.usecase

import kotlinx.coroutines.flow.Flow
import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class Update${pascal_name}UseCase(
    private val repository: ${pascal_name}Repository
) {
    operator fun invoke($camel_name: $pascal_name): Flow<Result<$pascal_name>> =
        repository.update${pascal_name}($camel_name)
}"

    # Delete UseCase
    write_file "$src_path/usecase/Delete${pascal_name}UseCase.kt" "package mx.dobify.domain.$package_name.usecase

import kotlinx.coroutines.flow.Flow
import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class Delete${pascal_name}UseCase(
    private val repository: ${pascal_name}Repository
) {
    operator fun invoke(id: String): Flow<Result<Unit>> =
        repository.delete${pascal_name}(id)
}"

    # Sync UseCase
    write_file "$src_path/usecase/Sync${plural_pascal}UseCase.kt" "package mx.dobify.domain.$package_name.usecase

import mx.dobify.core.common.Result
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class Sync${plural_pascal}UseCase(
    private val repository: ${pascal_name}Repository
) {
    suspend operator fun invoke(): Result<Unit> = repository.sync${plural_pascal}()
}"

    # DI Module
    write_file "$src_path/di/${pascal_name}Module.kt" "package mx.dobify.domain.$package_name.di

import mx.dobify.domain.$package_name.usecase.Create${pascal_name}UseCase
import mx.dobify.domain.$package_name.usecase.Delete${pascal_name}UseCase
import mx.dobify.domain.$package_name.usecase.Get${pascal_name}UseCase
import mx.dobify.domain.$package_name.usecase.Get${plural_pascal}UseCase
import mx.dobify.domain.$package_name.usecase.GetPaged${plural_pascal}UseCase
import mx.dobify.domain.$package_name.usecase.Sync${plural_pascal}UseCase
import mx.dobify.domain.$package_name.usecase.Update${pascal_name}UseCase
import org.koin.dsl.module

val ${camel_name}Module = module {
    factory { Get${pascal_name}UseCase(get()) }
    factory { Get${plural_pascal}UseCase(get()) }
    factory { GetPaged${plural_pascal}UseCase(get()) }
    factory { Create${pascal_name}UseCase(get()) }
    factory { Update${pascal_name}UseCase(get()) }
    factory { Delete${pascal_name}UseCase(get()) }
    factory { Sync${plural_pascal}UseCase(get()) }
}"

    update_settings "domain" "$module_name"
    echo "  Domain module created"
}

# Create data module
create_data_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local package_name=$(echo "$module_name" | tr -d '-')  # Remove hyphens for package
    local pascal_name=$(to_pascal_case "$name")
    local plural_pascal=$(pluralize "$pascal_name")
    local camel_name=$(to_camel_case "$name")
    local module_dir="$PROJECT_ROOT/data/$module_name"

    if [ -d "$module_dir" ]; then
        echo -e "${YELLOW}  Data module '$module_name' already exists, skipping...${NC}"
        return
    fi

    local src_path="$module_dir/src/commonMain/kotlin/mx/dobify/data/$package_name"

    # build.gradle.kts
    write_file "$module_dir/build.gradle.kts" "plugins {
    id(\"kmp.library\")
    alias(libs.plugins.kotlinSerialization)
}

android {
    namespace = \"mx.dobify.data.$package_name\"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.coroutines.core)
            implementation(libs.koin.core)
            implementation(libs.ktor.client.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.androidx.paging.common)
            implementation(project(\":core:common\"))
            implementation(project(\":core:network\"))
            implementation(project(\":core:database\"))
            implementation(project(\":core:sync\"))
            implementation(project(\":domain:$module_name\"))
        }
    }
}"

    # Generate DTO fields and constructor params
    local dto_fields=$(generate_dto_fields)
    local dto_constructor_params=$(generate_dto_constructor_params "$camel_name")

    # Generate simple field assignments for toDomain (DTO uses same types as domain)
    local dto_to_domain=""
    for i in "${!FIELD_NAMES[@]}"; do
        dto_to_domain+="        ${FIELD_NAMES[$i]} = ${FIELD_NAMES[$i]},\\n"
    done
    dto_to_domain=$(printf '%b' "$dto_to_domain")

    # DTO
    write_file "$src_path/model/${pascal_name}Dto.kt" "package mx.dobify.data.$package_name.model

import kotlinx.serialization.Serializable
import mx.dobify.domain.$package_name.model.$pascal_name

@Serializable
data class ${pascal_name}Dto(
    val id: String,
${dto_fields}
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val deletedAt: String? = null
) {
    constructor($camel_name: $pascal_name) : this(
        id = $camel_name.id,
${dto_constructor_params}
        createdAt = $camel_name.createdAt,
        updatedAt = $camel_name.updatedAt,
        deletedAt = $camel_name.deletedAt
    )

    fun toDomain() = $pascal_name(
        id = id,
${dto_to_domain}
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt
    )
}"

    # API
    write_file "$src_path/remote/${pascal_name}Api.kt" "package mx.dobify.data.$package_name.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import mx.dobify.core.common.util.PaginatedResponse
import mx.dobify.core.network.model.ApiResponse
import mx.dobify.data.$package_name.model.${pascal_name}Dto

class ${pascal_name}Api(private val client: HttpClient) {

    companion object {
        private const val BASE_URL = \"http://192.168.1.66\"
    }

    // GET /${module_name} (index with pagination + delta sync)
    suspend fun index(
        page: Int = 1,
        perPage: Int = 10,
        search: String? = null,
        since: Long? = null
    ): PaginatedResponse<${pascal_name}Dto> =
        client.get(\"\$BASE_URL/${module_name}\") {
            parameter(\"page\", page)
            parameter(\"per_page\", perPage)
            search?.let { parameter(\"search\", it) }
            since?.let { parameter(\"since\", it) }
        }.body()

    // GET /${module_name}/{id} (show)
    suspend fun show(id: String): ApiResponse<${pascal_name}Dto> =
        client.get(\"\$BASE_URL/${module_name}/\$id\").body()

    // POST /${module_name} (store)
    suspend fun store(request: ${pascal_name}Dto): ApiResponse<${pascal_name}Dto> =
        client.post(\"\$BASE_URL/${module_name}\") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

    // PUT /${module_name}/{id} (update)
    suspend fun update(id: String, request: ${pascal_name}Dto): ApiResponse<${pascal_name}Dto> =
        client.put(\"\$BASE_URL/${module_name}/\$id\") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

    // DELETE /${module_name}/{id} (destroy)
    suspend fun destroy(id: String) {
        client.delete(\"\$BASE_URL/${module_name}/\$id\")
    }
}"

    # Remote DataSource
    write_file "$src_path/datasource/${pascal_name}RemoteDataSource.kt" "package mx.dobify.data.$package_name.datasource

import mx.dobify.core.common.util.PaginatedResponse
import mx.dobify.core.network.model.ApiResponse
import mx.dobify.data.$package_name.model.${pascal_name}Dto
import mx.dobify.data.$package_name.remote.${pascal_name}Api

interface ${pascal_name}RemoteDataSource {
    suspend fun index(page: Int, perPage: Int, search: String?, since: Long?): PaginatedResponse<${pascal_name}Dto>
    suspend fun show(id: String): ApiResponse<${pascal_name}Dto>
    suspend fun store(dto: ${pascal_name}Dto): ApiResponse<${pascal_name}Dto>
    suspend fun update(id: String, dto: ${pascal_name}Dto): ApiResponse<${pascal_name}Dto>
    suspend fun destroy(id: String)
}

class ${pascal_name}RemoteDataSourceImpl(
    private val api: ${pascal_name}Api
) : ${pascal_name}RemoteDataSource {

    override suspend fun index(
        page: Int,
        perPage: Int,
        search: String?,
        since: Long?
    ): PaginatedResponse<${pascal_name}Dto> =
        api.index(page, perPage, search, since)

    override suspend fun show(id: String): ApiResponse<${pascal_name}Dto> =
        api.show(id)

    override suspend fun store(dto: ${pascal_name}Dto): ApiResponse<${pascal_name}Dto> =
        api.store(dto)

    override suspend fun update(id: String, dto: ${pascal_name}Dto): ApiResponse<${pascal_name}Dto> =
        api.update(id, dto)

    override suspend fun destroy(id: String) =
        api.destroy(id)
}"

    # Generate mapper code
    local entity_to_domain=$(generate_entity_to_domain)
    local domain_to_entity=$(generate_domain_to_entity)

    # Local DataSource
    write_file "$src_path/datasource/${pascal_name}LocalDataSource.kt" "package mx.dobify.data.$package_name.datasource

import kotlinx.coroutines.flow.Flow
import mx.dobify.core.database.dao.${pascal_name}Dao
import mx.dobify.database.${pascal_name}Entity
import mx.dobify.domain.$package_name.model.$pascal_name

interface ${pascal_name}LocalDataSource {
    fun observeAll(): Flow<List<${pascal_name}Entity>>
    fun getPaged(search: String?, limit: Long, offset: Long): List<${pascal_name}Entity>
    fun count(search: String?): Long
    fun getById(id: String): ${pascal_name}Entity?
    fun getPending(): List<${pascal_name}Entity>
    fun getLastSyncTimestamp(): Long?
    suspend fun store(entity: ${pascal_name}Entity)
    suspend fun storeBatch(entities: List<${pascal_name}Entity>)
    suspend fun update(entity: ${pascal_name}Entity)
    suspend fun deleteById(id: String)
    suspend fun deleteAll()
}

class ${pascal_name}LocalDataSourceImpl(
    private val dao: ${pascal_name}Dao
) : ${pascal_name}LocalDataSource {

    override fun observeAll(): Flow<List<${pascal_name}Entity>> =
        dao.getAll()

    override fun getPaged(search: String?, limit: Long, offset: Long): List<${pascal_name}Entity> =
        dao.getPaged(search, limit, offset)

    override fun count(search: String?): Long =
        dao.count(search)

    override fun getById(id: String): ${pascal_name}Entity? =
        dao.getById(id)

    override fun getPending(): List<${pascal_name}Entity> =
        dao.getPending()

    override fun getLastSyncTimestamp(): Long? =
        dao.getLastSyncTimestamp()

    override suspend fun store(entity: ${pascal_name}Entity) =
        dao.insert(entity)

    override suspend fun storeBatch(entities: List<${pascal_name}Entity>) =
        dao.insertBatch(entities)

    override suspend fun update(entity: ${pascal_name}Entity) =
        dao.update(entity)

    override suspend fun deleteById(id: String) =
        dao.deleteById(id)

    override suspend fun deleteAll() =
        dao.deleteAll()
}

// Entity -> Domain mapper
fun ${pascal_name}Entity.toDomain() = $pascal_name(
    id = id,
${entity_to_domain}
    syncStatus = sync_status,
    retryCount = retry_count.toInt(),
    lastSyncAttemptAt = last_sync_attempt_at,
    createdAt = created_at,
    updatedAt = updated_at,
    deletedAt = deleted_at
)

// Domain -> Entity mapper
fun $pascal_name.toEntity() = ${pascal_name}Entity(
    id = id,
${domain_to_entity}
    sync_status = syncStatus,
    retry_count = retryCount.toLong(),
    last_sync_attempt_at = lastSyncAttemptAt,
    created_at = createdAt,
    updated_at = updatedAt,
    deleted_at = deletedAt
)"

    # Repository Implementation
    write_file "$src_path/repository/${pascal_name}RepositoryImpl.kt" "package mx.dobify.data.$package_name.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mx.dobify.core.common.util.currentMillis
import mx.dobify.core.common.util.currentTimestamp
import mx.dobify.core.common.Result
import mx.dobify.core.sync.Syncable
import mx.dobify.core.sync.SyncStatus
import mx.dobify.data.$package_name.datasource.${pascal_name}LocalDataSource
import mx.dobify.data.$package_name.datasource.${pascal_name}RemoteDataSource
import mx.dobify.data.$package_name.datasource.toDomain
import mx.dobify.data.$package_name.datasource.toEntity
import mx.dobify.data.$package_name.model.${pascal_name}Dto
import mx.dobify.core.common.util.PaginatedResponse
import mx.dobify.core.common.util.PaginationMeta
import mx.dobify.domain.$package_name.model.$pascal_name
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository

class ${pascal_name}RepositoryImpl(
    private val remoteDataSource: ${pascal_name}RemoteDataSource,
    private val localDataSource: ${pascal_name}LocalDataSource
) : ${pascal_name}Repository, Syncable {

    override val syncKey: String = \"${module_name}\"

    override fun getAll(): Flow<Result<List<$pascal_name>>> = flow {
        emit(Result.Loading)
        localDataSource.observeAll().collect { entities ->
            emit(Result.Success(entities.map { it.toDomain() }))
        }
    }

    override fun get${plural_pascal}Paged(search: String?): Flow<PagingData<$pascal_name>> {
        return Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                enablePlaceholders = false,
                prefetchDistance = 3
            ),
            pagingSourceFactory = { Local${pascal_name}PagingSource(localDataSource, search) }
        ).flow
    }

    override fun get${plural_pascal}(page: Int, search: String?): Flow<Result<PaginatedResponse<$pascal_name>>> = flow {
        emit(Result.Loading)
        val offset = (page - 1) * PAGE_SIZE
        val items = localDataSource.getPaged(search, PAGE_SIZE.toLong(), offset.toLong())
        val total = localDataSource.count(search)
        val lastPage = ((total + PAGE_SIZE - 1) / PAGE_SIZE).toInt()

        if (items.isNotEmpty()) {
            emit(Result.Success(PaginatedResponse(
                data = items.map { it.toDomain() },
                meta = PaginationMeta(
                    currentPage = page,
                    lastPage = lastPage,
                    perPage = PAGE_SIZE,
                    total = total.toInt(),
                    from = offset + 1,
                    to = offset + items.size
                )
            )))
        } else {
            emit(Result.Error(Exception(\"No ${camel_name}s found\")))
        }
    }

    override fun get${pascal_name}(id: String): Flow<Result<$pascal_name>> = flow {
        emit(Result.Loading)
        val entity = localDataSource.getById(id)
        if (entity != null) {
            emit(Result.Success(entity.toDomain()))
        } else {
            emit(Result.Error(Exception(\"${pascal_name} not found\")))
        }
    }

    // Offline-first: save locally immediately, sync later via WorkManager
    override fun create${pascal_name}($camel_name: $pascal_name): Flow<Result<$pascal_name>> = flow {
        emit(Result.Loading)
        val pending = $camel_name.copy(
            syncStatus = SyncStatus.PENDING_CREATE,
            createdAt = currentTimestamp(),
            updatedAt = currentTimestamp()
        )
        localDataSource.store(pending.toEntity())
        emit(Result.Success(pending))
    }

    // Offline-first: update locally immediately, sync later via WorkManager
    override fun update${pascal_name}($camel_name: $pascal_name): Flow<Result<$pascal_name>> = flow {
        emit(Result.Loading)
        val pending = $camel_name.copy(
            syncStatus = if ($camel_name.syncStatus == SyncStatus.PENDING_CREATE) {
                SyncStatus.PENDING_CREATE // Keep as pending create if never synced
            } else {
                SyncStatus.PENDING_UPDATE
            },
            updatedAt = currentTimestamp()
        )
        localDataSource.update(pending.toEntity())
        emit(Result.Success(pending))
    }

    // Offline-first: mark for deletion, sync later via WorkManager
    override fun delete${pascal_name}(id: String): Flow<Result<Unit>> = flow {
        emit(Result.Loading)
        val entity = localDataSource.getById(id)
        if (entity != null) {
            val domain = entity.toDomain()
            if (domain.syncStatus == SyncStatus.PENDING_CREATE) {
                // Never synced to server, safe to delete locally
                localDataSource.deleteById(id)
            } else {
                // Mark for deletion, WorkManager will sync
                val pending = domain.copy(
                    syncStatus = SyncStatus.PENDING_DELETE,
                    updatedAt = currentTimestamp()
                )
                localDataSource.update(pending.toEntity())
            }
        }
        emit(Result.Success(Unit))
    }

    // Called by WorkManager to sync pending changes to server
    override suspend fun sync${plural_pascal}(): Result<Unit> {
        return try {
            // 1. Push pending local changes to server
            syncPendingToServer()

            // 2. Pull latest from server
            val allItems = mutableListOf<$pascal_name>()
            var currentPage = 1
            var lastPage = 1

            do {
                val response = remoteDataSource.index(
                    page = currentPage,
                    perPage = 100,
                    search = null,
                    since = localDataSource.getLastSyncTimestamp()
                )
                allItems.addAll(response.data.map { it.toDomain() })
                lastPage = response.meta.lastPage
                currentPage++
            } while (currentPage <= lastPage)

            // 3. Merge: keep pending local items, upsert synced ones (server-deleted removed locally)
            val pendingIds = localDataSource.getPending().map { it.id }.toSet()
            allItems
                .filter { it.id !in pendingIds }
                .forEach { item ->
                    upsert${pascal_name}(
                        item.copy(
                            syncStatus = SyncStatus.SYNCED,
                            lastSyncAttemptAt = currentMillis()
                        )
                    )
                }

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    private suspend fun syncPendingToServer() {
        val pendingItems = localDataSource.getPending()

        for (entity in pendingItems) {
            val item = entity.toDomain()
            try {
                when (item.syncStatus) {
                    SyncStatus.PENDING_CREATE -> {
                        val response = remoteDataSource.store(${pascal_name}Dto(item))
                        val synced = response.data.toDomain().copy(syncStatus = SyncStatus.SYNCED)
                        localDataSource.update(synced.toEntity())
                    }
                    SyncStatus.PENDING_UPDATE -> {
                        val response = remoteDataSource.update(item.id, ${pascal_name}Dto(item))
                        val synced = response.data.toDomain().copy(syncStatus = SyncStatus.SYNCED)
                        localDataSource.update(synced.toEntity())
                    }
                    SyncStatus.PENDING_DELETE -> {
                        remoteDataSource.destroy(item.id)
                        localDataSource.deleteById(item.id)
                    }
                }
            } catch (e: Exception) {
                val updated = item.copy(
                    retryCount = item.retryCount + 1,
                    lastSyncAttemptAt = currentMills(),
                    updatedAt = currentTimestamp()
                )
                localDataSource.update(updated.toEntity())
            }
        }
    }

    // Server-deleted records are removed locally too. deleteById is idempotent,
    // so a delete that arrives before the row exists is a harmless no-op.
    private suspend fun upsert${pascal_name}(item: $pascal_name) {
        if (item.deletedAt != null) {
            localDataSource.deleteById(item.id)
            return
        }
        val entity = item.toEntity()
        if (localDataSource.getById(item.id) != null) {
            localDataSource.update(entity)
        } else {
            localDataSource.store(entity)
        }
    }

    companion object {
        private const val PAGE_SIZE = 20
    }

    override suspend fun sync(): Result<Unit> = sync${plural_pascal}()
}

private class Local${pascal_name}PagingSource(
    private val localDataSource: ${pascal_name}LocalDataSource,
    private val search: String?
) : PagingSource<Int, $pascal_name>() {

    override fun getRefreshKey(state: PagingState<Int, $pascal_name>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            state.closestPageToPosition(anchorPosition)?.prevKey?.plus(1)
                ?: state.closestPageToPosition(anchorPosition)?.nextKey?.minus(1)
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, $pascal_name> {
        val page = params.key ?: 0
        val offset = page * params.loadSize

        return try {
            val items = localDataSource.getPaged(
                search = search,
                limit = params.loadSize.toLong(),
                offset = offset.toLong()
            ).map { it.toDomain() }

            val total = localDataSource.count(search)
            val hasMore = offset + items.size < total

            LoadResult.Page(
                data = items,
                prevKey = if (page == 0) null else page - 1,
                nextKey = if (hasMore) page + 1 else null
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}"

    # DI Module
    write_file "$src_path/di/${pascal_name}DataModule.kt" "package mx.dobify.data.$package_name.di

import mx.dobify.core.sync.SyncManager
import mx.dobify.core.sync.Syncable
import mx.dobify.data.$package_name.datasource.${pascal_name}LocalDataSource
import mx.dobify.data.$package_name.datasource.${pascal_name}LocalDataSourceImpl
import mx.dobify.data.$package_name.datasource.${pascal_name}RemoteDataSource
import mx.dobify.data.$package_name.datasource.${pascal_name}RemoteDataSourceImpl
import mx.dobify.data.$package_name.remote.${pascal_name}Api
import mx.dobify.data.$package_name.repository.${pascal_name}RepositoryImpl
import mx.dobify.domain.$package_name.repository.${pascal_name}Repository
import org.koin.dsl.module

val ${camel_name}DataModule = module {
    single { ${pascal_name}Api(get()) }
    single<${pascal_name}RemoteDataSource> { ${pascal_name}RemoteDataSourceImpl(get()) }
    single<${pascal_name}LocalDataSource> { ${pascal_name}LocalDataSourceImpl(get()) }
    single<${pascal_name}Repository> {
        ${pascal_name}RepositoryImpl(get(), get()).also { repo ->
            get<SyncManager>().registerSyncable(repo as Syncable)
        }
    }
}"

    update_settings "data" "$module_name"
    echo "  Data module created"
}

# Create domain + data modules
create_domain_data_modules() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local pascal_name=$(to_pascal_case "$name")
    local camel_name=$(to_camel_case "$name")

    echo -e "\n${GREEN}Creating domain + data modules with offline-first CRUD: $module_name${NC}"

    # Collect business fields interactively
    collect_fields

    # Create SQLDelight and DAO files in core/database
    create_sq_file "$name"
    create_dao_file "$name"
    add_dao_to_database_module "$name"

    # Create domain module with full use cases
    create_domain_module "$name"

    # Create data module with local/remote data sources
    create_data_module "$name"

    # Register in AppModule.kt and composeApp/build.gradle.kts
    add_modules_to_app_module "$name"
    add_deps_to_compose_app_gradle "$name"
    add_repo_touch_to_init_sync "$name"

    echo -e "\n${GREEN}✓ Domain and Data modules for '$module_name' created with offline-first support!${NC}"
    echo -e "\n${YELLOW}Next steps:${NC}"
    echo "  1. Run Gradle sync to generate SQLDelight code"
}

# Create full vertical slice: sqldelight + dao + domain + data + feature (CRUD)
create_full_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')

    echo -e "\n${GREEN}Creating full CRUD slice (domain + data + feature): $module_name${NC}"

    # Collect business fields once; all generators reuse FIELD_* arrays
    collect_fields

    create_sq_file "$name"
    create_dao_file "$name"
    add_dao_to_database_module "$name"
    create_domain_module "$name"
    create_data_module "$name"
    add_modules_to_app_module "$name"
    add_deps_to_compose_app_gradle "$name"
    add_repo_touch_to_init_sync "$name"

    # Feature reuses the already-collected fields
    create_feature_module "$name"

    echo -e "\n${GREEN}✓ Full CRUD slice for '$module_name' created!${NC}"
    echo -e "\n${YELLOW}Next steps:${NC}"
    echo "  1. Run Gradle sync to generate SQLDelight code"
    echo "  2. Wire ${pascal_name}Screen / Create / Edit into navigation"
}

# Remove include from settings.gradle.kts
remove_from_settings() {
    local type="$1"
    local name="$2"
    local settings_file="$PROJECT_ROOT/settings.gradle.kts"
    local include_stmt="include(\":$type:$name\")"

    if grep -q "$include_stmt" "$settings_file"; then
        sed -i '' "/$include_stmt/d" "$settings_file"
        echo "  Removed from settings.gradle.kts: $type:$name"
    fi
}

# Delete feature module
delete_feature_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local module_dir="$PROJECT_ROOT/feature/$module_name"

    if [ ! -d "$module_dir" ]; then
        echo -e "${RED}Error: Feature module '$module_name' does not exist!${NC}"
        exit 1
    fi

    echo -e "\n${YELLOW}Deleting feature module: $module_name${NC}"
    echo -e "  Directory: $module_dir"

    read -p "Are you sure? (y/N): " confirm
    if [[ "$confirm" != "y" && "$confirm" != "Y" ]]; then
        echo "Aborted."
        exit 0
    fi

    rm -rf "$module_dir"
    echo "  Deleted: feature/$module_name/"

    remove_from_settings "feature" "$module_name"
    remove_feature_from_compose_app_gradle "$name"
    remove_feature_from_app_module "$name"

    echo -e "\n${GREEN}✓ Feature module '$module_name' deleted!${NC}"
    echo -e "\n${YELLOW}Next steps:${NC}"
    echo "  1. Remove navigation routes"
    echo "  2. Run Gradle sync"
}

# Delete domain module
delete_domain_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local module_dir="$PROJECT_ROOT/domain/$module_name"

    if [ -d "$module_dir" ]; then
        rm -rf "$module_dir"
        echo "  Deleted: domain/$module_name/"
        remove_from_settings "domain" "$module_name"
    else
        echo -e "${YELLOW}  Domain module '$module_name' not found, skipping...${NC}"
    fi
}

# Delete data module
delete_data_module() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local module_dir="$PROJECT_ROOT/data/$module_name"

    if [ -d "$module_dir" ]; then
        rm -rf "$module_dir"
        echo "  Deleted: data/$module_name/"
        remove_from_settings "data" "$module_name"
    else
        echo -e "${YELLOW}  Data module '$module_name' not found, skipping...${NC}"
    fi
}

# Delete SQLDelight .sq file
delete_sq_file() {
    local name="$1"
    local pascal_name=$(to_pascal_case "$name")
    local sq_file="$PROJECT_ROOT/core/database/src/commonMain/sqldelight/mx/dobify/database/${pascal_name}.sq"

    if [ -f "$sq_file" ]; then
        rm -f "$sq_file"
        echo "  Deleted: ${pascal_name}.sq"
    else
        echo -e "${YELLOW}  SQLDelight file '${pascal_name}.sq' not found, skipping...${NC}"
    fi
}

# Delete DAO file
delete_dao_file() {
    local name="$1"
    local pascal_name=$(to_pascal_case "$name")
    local dao_file="$PROJECT_ROOT/core/database/src/commonMain/kotlin/dao/${pascal_name}Dao.kt"

    if [ -f "$dao_file" ]; then
        rm -f "$dao_file"
        echo "  Deleted: ${pascal_name}Dao.kt"
    else
        echo -e "${YELLOW}  DAO '${pascal_name}Dao.kt' not found, skipping...${NC}"
    fi
}

# Remove DAO from DatabaseModule.kt
remove_dao_from_database_module() {
    local name="$1"
    local pascal_name=$(to_pascal_case "$name")
    local db_module="$PROJECT_ROOT/core/database/src/commonMain/kotlin/di/DatabaseModule.kt"

    if [ ! -f "$db_module" ]; then
        echo -e "${YELLOW}  DatabaseModule.kt not found, skipping DAO removal...${NC}"
        return
    fi

    local modified=false

    # Remove import line
    if grep -q "import.*${pascal_name}Dao" "$db_module"; then
        sed -i '' "/import.*${pascal_name}Dao/d" "$db_module"
        modified=true
    fi

    # Remove single { XxxDao(get()) } line
    if grep -q "single { ${pascal_name}Dao(get()) }" "$db_module"; then
        sed -i '' "/single { ${pascal_name}Dao(get()) }/d" "$db_module"
        modified=true
    fi

    if [ "$modified" = true ]; then
        echo "  Removed ${pascal_name}Dao from DatabaseModule.kt"
    else
        echo -e "${YELLOW}  ${pascal_name}Dao not found in DatabaseModule.kt, skipping...${NC}"
    fi
}

# Delete domain + data modules
delete_domain_data_modules() {
    local name="$1"
    local module_name=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    local pascal_name=$(to_pascal_case "$name")
    local camel_name=$(to_camel_case "$name")

    local domain_exists=false
    local data_exists=false
    local sq_exists=false
    local dao_exists=false

    [ -d "$PROJECT_ROOT/domain/$module_name" ] && domain_exists=true
    [ -d "$PROJECT_ROOT/data/$module_name" ] && data_exists=true
    [ -f "$PROJECT_ROOT/core/database/src/commonMain/sqldelight/mx/dobify/database/${pascal_name}.sq" ] && sq_exists=true
    [ -f "$PROJECT_ROOT/core/database/src/commonMain/kotlin/dao/${pascal_name}Dao.kt" ] && dao_exists=true

    if [ "$domain_exists" = false ] && [ "$data_exists" = false ] && [ "$sq_exists" = false ] && [ "$dao_exists" = false ]; then
        echo -e "${RED}Error: No files found for module '$module_name'!${NC}"
        exit 1
    fi

    echo -e "\n${YELLOW}Deleting domain + data modules: $module_name${NC}"
    [ "$domain_exists" = true ] && echo "  - domain/$module_name/"
    [ "$data_exists" = true ] && echo "  - data/$module_name/"
    [ "$sq_exists" = true ] && echo "  - core/database/.../sqldelight/${pascal_name}.sq"
    [ "$dao_exists" = true ] && echo "  - core/database/.../dao/${pascal_name}Dao.kt"

    read -p "Are you sure? (y/N): " confirm
    if [[ "$confirm" != "y" && "$confirm" != "Y" ]]; then
        echo "Aborted."
        exit 0
    fi

    delete_domain_module "$name"
    delete_data_module "$name"
    delete_sq_file "$name"
    delete_dao_file "$name"
    remove_dao_from_database_module "$name"
    remove_modules_from_app_module "$name"
    remove_deps_from_compose_app_gradle "$name"
    remove_repo_touch_from_init_sync "$name"

    echo -e "\n${GREEN}✓ Domain and Data modules for '$module_name' deleted!${NC}"
    echo -e "\n${YELLOW}Next steps:${NC}"
    echo "  1. Run Gradle sync"
}

# Show usage
show_usage() {
    echo "Usage: $0 <action> <type> <name>"
    echo ""
    echo "Actions:"
    echo "  create, new, add     Create a new module"
    echo "  delete, rm, remove   Delete an existing module"
    echo ""
    echo "Types:"
    echo "  feature, 1           Feature module (CRUD UI; needs matching domain/data)"
    echo "  domain, data, 2      Domain + Data modules"
    echo "  full, 3              Full vertical slice: domain + data + feature (CRUD)"
    echo ""
    echo "Examples:"
    echo "  $0 create full orders        # complete CRUD slice end-to-end"
    echo "  $0 create feature orders"
    echo "  $0 delete feature orders"
    echo "  $0 create domain suppliers"
    echo "  $0 delete domain suppliers"
    echo ""
    echo "Interactive mode: $0"
}

# Main
echo "=== Dobify Module Generator ==="

# Parse arguments or interactive mode
if [ $# -ge 3 ]; then
    ACTION="$1"
    TYPE="$2"
    NAME="$3"
elif [ $# -ge 2 ]; then
    # Legacy mode: type name (assumes create)
    ACTION="create"
    TYPE="$1"
    NAME="$2"
elif [ $# -eq 1 ] && [[ "$1" == "-h" || "$1" == "--help" ]]; then
    show_usage
    exit 0
else
    echo ""
    read -p "Action? (1=create, 2=delete): " ACTION
    read -p "Type? (1=feature, 2=domain+data, 3=full slice): " TYPE
    read -p "Module name (e.g., orders, customers): " NAME
fi

if [ -z "$NAME" ]; then
    echo -e "${RED}Error: Module name cannot be empty!${NC}"
    exit 1
fi

# Normalize action
case "$ACTION" in
    1|create|new|add) ACTION="create" ;;
    2|delete|rm|remove) ACTION="delete" ;;
    *)
        echo -e "${RED}Invalid action. Use: create or delete${NC}"
        show_usage
        exit 1
        ;;
esac

# Execute
case "$TYPE" in
    1|feature)
        if [ "$ACTION" = "create" ]; then
            create_feature_module "$NAME"
        else
            delete_feature_module "$NAME"
        fi
        ;;
    2|domain|data)
        if [ "$ACTION" = "create" ]; then
            create_domain_data_modules "$NAME"
        else
            delete_domain_data_modules "$NAME"
        fi
        ;;
    3|full)
        if [ "$ACTION" = "create" ]; then
            create_full_module "$NAME"
        else
            delete_feature_module "$NAME"
            delete_domain_data_modules "$NAME"
        fi
        ;;
    *)
        echo -e "${RED}Invalid type. Use: feature, domain, or full${NC}"
        show_usage
        exit 1
        ;;
esac
