-- Ventana de ajustes: música, efectos, gráficos bajos y temblor.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Tema = require(ReplicatedStorage:WaitForChild("Shared").Tema)
local Kit = require(script.Parent.Kit)
local Ajustes = require(script.Parent.Parent.Ajustes)

local C = Tema.Colores
local PanelAjustes = {}

local _, raiz = Kit.pantalla("Ajustes", 40)

local panel = Kit.panel({
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.5),
	Size = UDim2.fromOffset(560, 470),
	Visible = false,
	Parent = raiz,
})

local function dibujar()
	Kit.limpiar(panel)
	local v = Ajustes.valores
	Kit.texto({
		Text = "⚙️ Ajustes",
		TextColor3 = C.Azul,
		Position = UDim2.fromOffset(20, 14),
		Size = UDim2.new(1, -100, 0, 54),
		TextXAlignment = Enum.TextXAlignment.Left,
		Parent = panel,
	})
	Kit.boton("✖", C.Rojo, function()
		panel.Visible = false
	end, { AnchorPoint = Vector2.new(1, 0), Position = UDim2.new(1, -16, 0, 14), Size = UDim2.fromOffset(54, 54), Parent = panel })

	local function fila(y: number, etiqueta: string)
		Kit.texto({
			Text = etiqueta,
			TextColor3 = C.Oscuro,
			ConBorde = false,
			Position = UDim2.fromOffset(24, y),
			Size = UDim2.fromOffset(240, 60),
			TextXAlignment = Enum.TextXAlignment.Left,
			Parent = panel,
		})
	end
	local function volumen(y: number, etiqueta: string, clave: string)
		fila(y, etiqueta)
		local valor = (v :: any)[clave] :: number
		Kit.boton("➖", C.Naranja, function()
			Ajustes.cambiar(clave, math.max(0, math.floor((valor - 0.2) * 10 + 0.5) / 10))
			dibujar()
		end, { Position = UDim2.fromOffset(280, y), Size = UDim2.fromOffset(64, 60), Parent = panel })
		Kit.texto({
			Text = `{math.floor(valor * 100 + 0.5)}%`,
			TextColor3 = C.Oscuro,
			ConBorde = false,
			Position = UDim2.fromOffset(350, y),
			Size = UDim2.fromOffset(100, 60),
			Parent = panel,
		})
		Kit.boton("➕", C.Verde, function()
			Ajustes.cambiar(clave, math.min(1, math.floor((valor + 0.2) * 10 + 0.5) / 10))
			dibujar()
		end, { Position = UDim2.fromOffset(456, y), Size = UDim2.fromOffset(64, 60), Parent = panel })
	end
	local function interruptor(y: number, etiqueta: string, clave: string)
		fila(y, etiqueta)
		local activo = (v :: any)[clave] == true
		Kit.boton(if activo then "SÍ" else "NO", if activo then C.Verde else C.Gris, function()
			Ajustes.cambiar(clave, not activo)
			dibujar()
		end, { Position = UDim2.fromOffset(280, y), Size = UDim2.fromOffset(240, 60), Parent = panel })
	end
	volumen(90, "🎵 Música", "musica")
	volumen(170, "🔊 Efectos", "efectos")
	interruptor(250, "📱 Gráficos bajos", "graficosBajos")
	interruptor(330, "📳 Temblor al chocar", "temblor")
end

function PanelAjustes.abrir()
	panel.Visible = not panel.Visible
	if panel.Visible then
		dibujar()
		Kit.pop(panel, 0.7)
	end
end

return PanelAjustes
