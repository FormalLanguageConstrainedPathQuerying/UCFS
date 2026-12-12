package org.ucfs.sv.grammar

import org.ucfs.grammar.combinator.Grammar
import org.ucfs.grammar.combinator.regexp.Nt
import org.ucfs.grammar.combinator.regexp.Option
import org.ucfs.grammar.combinator.regexp.many
import org.ucfs.grammar.combinator.regexp.or
import org.ucfs.grammar.combinator.regexp.times
import org.ucfs.rsm.symbol.Term

class SystemVerilogGrammar : Grammar() {
    val Source by Nt()
    val Module by Nt()
    val Package by Nt()
    val ModuleItem by Nt()
    val PackageItem by Nt()
    val ParameterList by Nt()
    val Parameter by Nt()
    val PortList by Nt()
    val Port by Nt()
    val DataType by Nt()
    val Direction by Nt()
    val Sign by Nt()
    val Range by Nt()
    val Statement by Nt()
    val Block by Nt()
    val IfStatement by Nt()
    val CaseStatement by Nt()
    val CaseKeyword by Nt()
    val CaseItem by Nt()
    val AssignmentStatement by Nt()
    val ContinuousAssign by Nt()
    val Declaration by Nt()
    val LocalParamDeclaration by Nt()
    val TypedefDeclaration by Nt()
    val AlwaysConstruct by Nt()
    val InitialConstruct by Nt()
    val EventControl by Nt()
    val EventExpression by Nt()
    val EventTerm by Nt()
    val Edge by Nt()
    val SystemTask by Nt()
    val SystemCall by Nt()
    val ExprList by Nt()
    val GenerateRegion by Nt()
    val GenerateItem by Nt()
    val Expr by Nt()
    val Unary by Nt()
    val UnaryOperator by Nt()
    val Primary by Nt()
    val BinaryOperator by Nt()
    val LValue by Nt()
    val AssignOperator by Nt()

    private val id = Term("IDENT")
    private val number = Term("NUMBER")
    private val string = Term("STRING")
    private val systemIdent = Term("SYSTEM_IDENT")
    private val macroIdent = Term("MACRO_IDENT")
    private val comma = Term(",")

    init {
        Source.asStart()

        Source /= many(Module or Package)

        Module /= t("module") * id * Option(ParameterList) * Option(PortList) * t(";") *
            many(ModuleItem) * t("endmodule")

        Package /= t("package") * id * t(";") * many(PackageItem) * t("endpackage")

        ModuleItem /= GenerateRegion or Statement

        PackageItem /= LocalParamDeclaration or TypedefDeclaration

        ParameterList /= t("#") * t("(") * Option(Parameter) * many(comma * Option(Parameter)) * t(")")

        Parameter /= Option(t("parameter")) * Option(DataType) * Option(Range) * id *
            Option(t("=") * Expr)

        PortList /= t("(") * Option(Port) * many(comma * Option(Port)) * t(")")

        Port /= Option(Direction) * Option(DataType) * Option(Sign) * Option(Range) * id

        DataType /= t("logic") or t("wire") or t("reg") or t("bit") or t("int")

        Direction /= t("input") or t("output") or t("inout")

        Sign /= t("signed") or t("unsigned")

        Range /= t("[") * Expr * Option(t(":") * Expr) * t("]")

        Statement /= Block or IfStatement or CaseStatement or AssignmentStatement or
            ContinuousAssign or Declaration or LocalParamDeclaration or TypedefDeclaration or
            AlwaysConstruct or InitialConstruct or SystemTask

        Block /= t("begin") * Option(t(":") * id) * many(Statement) * t("end")

        IfStatement /= t("if") * t("(") * Expr * t(")") * Statement *
            Option(t("else") * Statement)

        CaseStatement /= Option(t("unique")) * CaseKeyword * t("(") * Expr * t(")") *
            many(CaseItem) * t("endcase")

        CaseKeyword /= t("case") or t("casez") or t("casex")

        CaseItem /= (t("default") * t(":") * Statement) or (Expr * t(":") * Statement)

        AssignmentStatement /= LValue * AssignOperator * Expr * t(";")

        ContinuousAssign /= t("assign") * LValue * t("=") * Expr * t(";")

        Declaration /= DataType * Option(Sign) * Option(Range) * id *
            Option(t("=") * Expr) * t(";")

        LocalParamDeclaration /= t("localparam") * DataType * Option(Sign) * Option(Range) * id *
            t("=") * Expr * t(";")

        TypedefDeclaration /= t("typedef") * DataType * Option(Sign) * Option(Range) * id * t(";")

        AlwaysConstruct /= (t("always") or t("always_ff") or t("always_comb")) *
            Option(EventControl) * Statement

        InitialConstruct /= t("initial") * Statement

        EventControl /= t("@") * t("(") * EventExpression * t(")")

        EventExpression /= EventTerm * many(t("or") * EventTerm)

        EventTerm /= Option(Edge) * Expr

        Edge /= t("posedge") or t("negedge")

        SystemTask /= SystemCall * t(";")

        SystemCall /= systemIdent * t("(") * Option(ExprList) * t(")")

        ExprList /= Expr * many(comma * Expr)

        GenerateRegion /= t("generate") * many(GenerateItem) * t("endgenerate")

        GenerateItem /= IfStatement or Declaration or ContinuousAssign or AlwaysConstruct or
            InitialConstruct or TypedefDeclaration or LocalParamDeclaration or SystemTask

        Expr /= Unary * many(BinaryOperator * Unary)

        Unary /= many(UnaryOperator) * Primary

        UnaryOperator /= t("!") or t("~") or t("-") or t("+")

        Primary /= id or number or string or macroIdent or SystemCall or
            (t("{") * Expr * many(comma * Expr) * t("}"))

        BinaryOperator /= t("<=") or t(">=") or t("==") or t("!=") or t("&&") or t("||") or
            t("<<") or t(">>") or t("+") or t("-") or t("*") or t("/") or t("%") or
            t("&") or t("|") or t("^") or t("<") or t(">")

        LValue /= id * many(t("[") * Expr * t("]"))

        AssignOperator /= t("=") or t("<=")
    }

    private fun t(value: String): Term<String> = Term(value)
}
